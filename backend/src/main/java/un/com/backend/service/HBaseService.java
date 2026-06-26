package un.com.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.*;
import org.apache.hadoop.hbase.util.Bytes;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import un.com.backend.flink.entity.WeatherAlertRecord;
import un.com.backend.flink.entity.WeatherDataRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * HBase 数据操作服务（可选基础设施，完全降级安全）
 *
 * 设计原则：
 * 1. 后端启动不依赖 HBase ——所有 HBase 初始化在后台异步完成。
 * 2. HBase 不可达时，所有查询返回空列表，不抛异常，不影响其他功能。
 * 3. HBase 就绪后自动恢复，无需重启。
 */
@Slf4j
@Service
public class HBaseService {

    /** 允许 null —— HBase 不可用时 hbaseConnection Bean 可能为 null */
    @Autowired(required = false)
    private Connection hbaseConnection;

    /** HBase 是否已就绪（建表成功） */
    private final AtomicBoolean hbaseReady = new AtomicBoolean(false);

    // -------------------------------------------------------------------------
    // 异步初始化：Spring Boot 完全就绪后，在独立后台线程中尝试建表
    // 使用 @EventListener(ApplicationReadyEvent) 而非 @PostConstruct，
    // 确保完全不阻塞主启动线程。
    // -------------------------------------------------------------------------

    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void initTablesAsync() {
        if (hbaseConnection == null) {
            log.warn("[HBase] Connection 为 null，跳过表初始化（HBase 功能不可用）。");
            return;
        }

        // 首次等待 40 秒，给 HBase 容器充足初始化时间
        log.info("[HBase] 应用已就绪，等待 40 秒后开始初始化 HBase 表...");
        try {
            Thread.sleep(40_000);
        } catch (InterruptedException ie) {
            return;
        }

        // 最多重试 5 次，间隔 30 秒（总窗口 ~150 秒）
        for (int attempt = 1; attempt <= 5; attempt++) {
            try {
                doInitTables();
                hbaseReady.set(true);
                log.info("[HBase] ✅ 异步初始化完成，所有表已就绪！");
                return;
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                // Master 初始化中 → 不是错误，只是还没就绪
                if (msg.contains("Master is initializing") || msg.contains("PleaseHoldException")) {
                    log.info("[HBase] HBase Master 仍在初始化，第 {}/5 次等待，30 秒后重试...", attempt);
                } else {
                    log.warn("[HBase] 第 {}/5 次初始化失败: {}。{}",
                            attempt, msg,
                            attempt < 5 ? "30 秒后重试..." : "已放弃，HBase 功能暂时不可用。");
                }
                if (attempt < 5) {
                    try {
                        Thread.sleep(30_000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                } else {
                    log.error("[HBase] 5 次重试全部失败，HBase 功能不可用。请确认 HBase 容器正常启动。");
                }
            }
        }
    }

    private void doInitTables() throws Exception {
        try (Admin admin = hbaseConnection.getAdmin()) {
            // 气象表（原有）
            createTableIfAbsent(admin, "weather_realtime", new String[] { "cf" });
            createTableIfAbsent(admin, "weather_alerts", new String[] { "cf" });

            // 灾害监控表（disaster namespace）
            try {
                admin.getNamespaceDescriptor("disaster");
            } catch (Exception e) {
                admin.createNamespace(org.apache.hadoop.hbase.NamespaceDescriptor.create("disaster").build());
                log.info("[HBase] 创建 namespace: disaster");
            }
            createTableIfAbsent(admin, "disaster:event", new String[] { "info", "location", "metrics", "prediction" });
            createTableIfAbsent(admin, "disaster:alert", new String[] { "info", "location", "relation" });
            createTableIfAbsent(admin, "disaster:typhoon_track", new String[] { "info", "position" });
            createTableIfAbsent(admin, "disaster:weather_warning", new String[] { "info", "location" });
            createTableIfAbsent(admin, "disaster:monitor_region", new String[] { "info", "geo" });
        }
    }

    private void createTableIfAbsent(Admin admin, String tableName, String[] families) throws Exception {
        TableName tn = TableName.valueOf(tableName);
        if (!admin.tableExists(tn)) {
            log.info("[HBase] 创建表: {}", tableName);
            TableDescriptorBuilder builder = TableDescriptorBuilder.newBuilder(tn);
            for (String family : families) {
                builder.setColumnFamily(
                        ColumnFamilyDescriptorBuilder.newBuilder(Bytes.toBytes(family)).build());
            }
            admin.createTable(builder.build());
            log.info("[HBase] 表 {} 创建成功。", tableName);
        } else {
            log.info("[HBase] 表 {} 已存在，跳过创建。", tableName);
        }
    }

    // -------------------------------------------------------------------------
    // 查询：获取所有站点最新实时天气数据
    // -------------------------------------------------------------------------

    public List<WeatherDataRecord> getRealtimeData() {
        if (!hbaseReady.get() || hbaseConnection == null) {
            return Collections.emptyList();
        }
        List<WeatherDataRecord> records = new ArrayList<>();
        try (Table table = hbaseConnection.getTable(TableName.valueOf("weather_realtime"));
                ResultScanner scanner = table.getScanner(new Scan())) {
            byte[] family = Bytes.toBytes("cf");
            for (Result result : scanner) {
                if (result.isEmpty())
                    continue;
                records.add(parseWeatherRecord(result, family));
            }
        } catch (Exception e) {
            log.error("[HBase] 扫描实时气象数据失败: {}", e.getMessage());
        }
        return records;
    }

    // -------------------------------------------------------------------------
    // 查询：获取最新 N 条极端天气告警
    // -------------------------------------------------------------------------

    public List<WeatherAlertRecord> getLatestAlerts(int limit) {
        if (!hbaseReady.get() || hbaseConnection == null) {
            return Collections.emptyList();
        }
        List<WeatherAlertRecord> alerts = new ArrayList<>();
        Scan scan = new Scan();
        scan.setLimit(limit);
        try (Table table = hbaseConnection.getTable(TableName.valueOf("weather_alerts"));
                ResultScanner scanner = table.getScanner(scan)) {
            byte[] family = Bytes.toBytes("cf");
            for (Result result : scanner) {
                if (result.isEmpty())
                    continue;
                alerts.add(parseAlertRecord(result, family));
            }
        } catch (Exception e) {
            log.error("[HBase] 扫描告警数据失败: {}", e.getMessage());
        }
        return alerts;
    }

    /** HBase 是否已就绪（建表成功且连接正常） */
    public boolean isHbaseReady() {
        return hbaseReady.get();
    }

    /** 手动触发重新初始化 */
    public void reinit() {
        log.info("[HBase] 手动触发重新初始化...");

        // 最多重试 5 次，间隔 10 秒（手动触发，等待时间较短）
        for (int attempt = 1; attempt <= 5; attempt++) {
            try {
                doInitTables();
                hbaseReady.set(true);
                log.info("[HBase] 手动重新初始化完成！");
                return;
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                // Master 初始化中 → 不是错误，只是还没就绪
                if (msg.contains("Master is initializing") || msg.contains("PleaseHoldException")) {
                    log.info("[HBase] HBase Master 仍在初始化，第 {}/5 次等待，10 秒后重试...", attempt);
                } else {
                    log.warn("[HBase] 第 {}/5 次重新初始化失败: {}。{}",
                            attempt, msg,
                            attempt < 5 ? "10 秒后重试..." : "已放弃。");
                }
                if (attempt < 5) {
                    try {
                        Thread.sleep(10_000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("重新初始化被中断", ie);
                    }
                } else {
                    log.error("[HBase] 5 次重试全部失败，HBase 功能不可用。请确认 HBase 容器正常启动。");
                    throw new RuntimeException("重新初始化失败: HBase Master 长时间未就绪，请检查 HBase 容器状态。");
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 写入：实时气象数据
    // -------------------------------------------------------------------------

    public void insertWeatherData(WeatherDataRecord record) {
        if (!hbaseReady.get() || hbaseConnection == null) {
            log.debug("[HBase] 未就绪，跳过写入");
            return;
        }
        try {
            Table table = hbaseConnection.getTable(TableName.valueOf("weather_realtime"));
            try {
                byte[] family = Bytes.toBytes("cf");
                // 使用 stationId + timestamp 作为 rowkey，确保唯一性
                String rowKey = record.getStationId() + "_" + record.getTimestamp();
                Put put = new Put(Bytes.toBytes(rowKey));
                put.addColumn(family, Bytes.toBytes("cityName"), Bytes.toBytes(record.getCityName()));
                put.addColumn(family, Bytes.toBytes("timestamp"), Bytes.toBytes(String.valueOf(record.getTimestamp())));
                put.addColumn(family, Bytes.toBytes("temperature"),
                        Bytes.toBytes(String.valueOf(record.getTemperature())));
                put.addColumn(family, Bytes.toBytes("windSpeed"), Bytes.toBytes(String.valueOf(record.getWindSpeed())));
                put.addColumn(family, Bytes.toBytes("humidity"), Bytes.toBytes(String.valueOf(record.getHumidity())));
                put.addColumn(family, Bytes.toBytes("pressure"), Bytes.toBytes(String.valueOf(record.getPressure())));
                table.put(put);
            } finally {
                table.close();
            }
        } catch (Exception e) {
            log.error("[HBase] 写入气象数据失败: {}", e.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // 内部解析工具
    // -------------------------------------------------------------------------

    private WeatherDataRecord parseWeatherRecord(Result result, byte[] family) {
        WeatherDataRecord r = new WeatherDataRecord();
        r.setStationId(Bytes.toString(result.getRow()));
        r.setCityName(str(result, family, "cityName"));
        String ts = str(result, family, "timestamp");
        if (ts != null)
            r.setTimestamp(Long.parseLong(ts));
        String temp = str(result, family, "temperature");
        if (temp != null)
            r.setTemperature(Double.parseDouble(temp));
        String wind = str(result, family, "windSpeed");
        if (wind != null)
            r.setWindSpeed(Double.parseDouble(wind));
        String hum = str(result, family, "humidity");
        if (hum != null)
            r.setHumidity(Double.parseDouble(hum));
        String press = str(result, family, "pressure");
        if (press != null)
            r.setPressure(Double.parseDouble(press));
        return r;
    }

    private WeatherAlertRecord parseAlertRecord(Result result, byte[] family) {
        WeatherAlertRecord a = new WeatherAlertRecord();
        a.setStationId(str(result, family, "stationId"));
        a.setCityName(str(result, family, "cityName"));
        String ts = str(result, family, "timestamp");
        if (ts != null)
            a.setTimestamp(Long.parseLong(ts));
        a.setAlertType(str(result, family, "alertType"));
        String val = str(result, family, "alertValue");
        if (val != null)
            a.setAlertValue(Double.parseDouble(val));
        a.setMessage(str(result, family, "message"));
        return a;
    }

    private String str(Result result, byte[] family, String column) {
        byte[] value = result.getValue(family, Bytes.toBytes(column));
        return value != null ? Bytes.toString(value) : null;
    }
}
