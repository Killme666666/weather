package un.com.backend.controller;

import lombok.extern.slf4j.Slf4j;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import un.com.backend.flink.entity.WeatherAlertRecord;
import un.com.backend.flink.entity.WeatherDataRecord;
import un.com.backend.service.HBaseService;
import un.com.backend.service.RealtimeWeatherFetcherService;

import org.apache.hadoop.hbase.RegionMetrics;
import org.apache.hadoop.hbase.ServerName;
import org.apache.hadoop.hbase.Size;
import java.util.*;

/**
 * HBase 气象实时数据和模拟器控制 API 控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/weather/hbase")
public class HBaseWeatherController {

    @Autowired
    private HBaseService hbaseService;

    @Autowired
    private RealtimeWeatherFetcherService fetcherService;

    @Autowired(required = false)
    private Connection hbaseConnection;

    /**
     * 获取所有站点的最新实时天气监控数据 (从 HBase 读取)
     */
    @GetMapping("/realtime")
    public List<WeatherDataRecord> getRealtimeData() {
        return hbaseService.getRealtimeData();
    }

    /**
     * 获取最新 20 条极端天气告警记录 (从 HBase 读取)
     */
    @GetMapping("/alerts")
    public List<WeatherAlertRecord> getAlerts() {
        return hbaseService.getLatestAlerts(20);
    }

    /**
     * 获取数据采集器、HBase 就绪状态和测试模式状态
     */
    @GetMapping("/status")
    public Map<String, Object> getStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("running", fetcherService.isRunning());
        status.put("testAlertMode", fetcherService.isTestAlertMode());
        status.put("hbaseReady", hbaseService.isHbaseReady());
        return status;
    }

    /**
     * 获取数据分析页面所需的快照数据，减少前端高频多请求导致的闪烁与抖动
     */
    @GetMapping("/dashboard")
    public Map<String, Object> getDashboardSnapshot() {
        Map<String, Object> result = new HashMap<>();
        Map<String, Object> status = new HashMap<>();
        status.put("running", fetcherService.isRunning());
        status.put("testAlertMode", fetcherService.isTestAlertMode());
        status.put("hbaseReady", hbaseService.isHbaseReady());

        result.put("status", status);
        result.put("realtime", hbaseService.getRealtimeData());
        result.put("alerts", hbaseService.getLatestAlerts(20));
        result.put("serverTime", System.currentTimeMillis());
        result.put("recommendedPollIntervalMs", fetcherService.isRunning() ? 8000 : 15000);
        return result;
    }

    /**
     * 开启/关闭 模拟天气采集器 (抓取真实 API 数据并推送到 Kafka)
     */
    @PostMapping("/simulator/toggle")
    public Map<String, Object> toggleSimulator(@RequestParam boolean enable) {
        if (enable) {
            fetcherService.startFetcher();
        } else {
            fetcherService.stopFetcher();
        }

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("running", fetcherService.isRunning());
        res.put("message", enable ? "采集器已成功启动！" : "采集器已成功停止！");
        return res;
    }

    /**
     * 开启/关闭 极端天气注入测试模式
     */
    @PostMapping("/simulator/testmode")
    public Map<String, Object> toggleTestMode(@RequestParam boolean enable) {
        fetcherService.toggleTestAlertMode(enable);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("testAlertMode", fetcherService.isTestAlertMode());
        res.put("message", enable ? "已开启极端异常天气数据注入，可在数据看板观测 Flink 告警触发！" : "已关闭极端异常数据注入，恢复真实气象抓取。");
        return res;
    }

    /**
     * 手动触发 HBase 重新初始化
     */
    @PostMapping("/reinit")
    public Map<String, Object> reinitHBase() {
        Map<String, Object> result = new HashMap<>();
        try {
            hbaseService.reinit();
            result.put("success", true);
            result.put("message", "HBase 重新初始化已触发");
            result.put("hbaseReady", hbaseService.isHbaseReady());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "重新初始化失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 获取 HBase 表统计信息
     */
    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> tables = new ArrayList<>();

        // 使用正确的表名（与HBase实际表名一致）
        String[] tableNames = { "weather_realtime", "disaster:alert", "disaster:event" };
        String[] displayNames = { "weather_realtime", "disaster:alert", "disaster:event" };

        for (int i = 0; i < tableNames.length; i++) {
            Map<String, Object> tableInfo = new HashMap<>();
            tableInfo.put("table", displayNames[i]);
            tableInfo.put("status", "active");

            try {
                if (hbaseConnection != null) {
                    TableName tableName = TableName.valueOf(tableNames[i]);
                    try (Table table = hbaseConnection.getTable(tableName);
                            ResultScanner scanner = table.getScanner(new Scan())) {
                        long count = 0;
                        for (@SuppressWarnings("unused")
                        Result r : scanner) {
                            count++;
                        }
                        tableInfo.put("rows", count);

                        // 获取表大小
                        String size = getTableSize(tableName);
                        tableInfo.put("size", size);
                    }
                } else {
                    tableInfo.put("rows", "N/A");
                    tableInfo.put("size", "N/A");
                    tableInfo.put("status", "disconnected");
                }
            } catch (Exception e) {
                log.warn("获取表 {} 统计失败: {}", tableNames[i], e.getMessage());
                tableInfo.put("rows", 0);
                tableInfo.put("size", "N/A");
            }

            tables.add(tableInfo);
        }

        result.put("tables", tables);
        result.put("hbaseReady", hbaseService.isHbaseReady());
        return result;
    }

    /**
     * 获取 HBase 表的存储大小
     * 使用 HBase Admin API 获取 Region 信息
     */
    private String getTableSize(TableName tableName) {
        try {
            Admin admin = hbaseConnection.getAdmin();
            long totalSize = 0;

            // 获取表的所有 Region 信息
            List<RegionMetrics> regionMetricsList = new ArrayList<>();

            // 获取所有 RegionServer
            Collection<ServerName> servers = admin.getRegionServers();
            if (servers != null && !servers.isEmpty()) {
                for (ServerName server : servers) {
                    try {
                        // 获取每个 RegionServer 上的 Region 指标
                        List<RegionMetrics> metrics = admin.getRegionMetrics(server);
                        if (metrics != null) {
                            regionMetricsList.addAll(metrics);
                        }
                    } catch (Exception e) {
                        log.debug("获取 RegionServer {} 指标失败: {}", server, e.getMessage());
                    }
                }
            }

            // 遍历所有 Region，查找属于目标表的 Region
            String tableNameStr = tableName.getNameAsString();
            for (RegionMetrics metrics : regionMetricsList) {
                try {
                    String regionName = metrics.getNameAsString();
                    if (regionName != null && regionName.startsWith(tableNameStr)) {
                        // 获取 StoreFile 大小
                        Size storeFileSize = metrics.getStoreFileSize();
                        if (storeFileSize != null) {
                            totalSize += storeFileSize.get();
                        }
                        // 获取 MemStore 大小（内存中的数据）
                        Size memStoreSize = metrics.getMemStoreSize();
                        if (memStoreSize != null) {
                            totalSize += memStoreSize.get();
                        }
                    }
                } catch (Exception e) {
                    log.debug("解析 Region 指标失败: {}", e.getMessage());
                }
            }

            // 如果 API 方式获取不到，尝试使用文件系统方式
            if (totalSize == 0) {
                totalSize = getTableSizeFromFileSystem(tableNameStr);
            }

            // 格式化大小
            return formatSize(totalSize);
        } catch (Exception e) {
            log.debug("获取表 {} 大小失败: {}", tableName, e.getMessage());
            return "0 B";
        }
    }

    /**
     * 通过文件系统获取表大小（备用方案）
     */
    private long getTableSizeFromFileSystem(String tableName) {
        try {
            // 处理 namespace:table 格式的表名（如 disaster:alert -> disaster/alert）
            String tablePath = tableName.replace(":", "/");

            // HBase standalone 模式使用本地文件系统
            ProcessBuilder pb = new ProcessBuilder("docker", "exec", "hbase", "du", "-sb",
                    "/data/hbase/data/" + tablePath);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(process.getInputStream()));
            String line = reader.readLine();
            process.waitFor();

            if (line != null && !line.isEmpty() && !line.contains("No such file")) {
                // 输出格式: "92K\t/data/hbase/data/disaster/alert"
                String sizeStr = line.split("\\s+")[0];
                return parseSizeString(sizeStr);
            }
        } catch (Exception e) {
            log.debug("文件系统方式获取表大小失败: {}", e.getMessage());
        }
        return 0;
    }

    /**
     * 解析大小字符串（如 92K, 1M, 512B）
     */
    private long parseSizeString(String sizeStr) {
        try {
            sizeStr = sizeStr.trim().toUpperCase();
            long multiplier = 1;
            if (sizeStr.endsWith("K")) {
                multiplier = 1024;
                sizeStr = sizeStr.substring(0, sizeStr.length() - 1);
            } else if (sizeStr.endsWith("M")) {
                multiplier = 1024 * 1024;
                sizeStr = sizeStr.substring(0, sizeStr.length() - 1);
            } else if (sizeStr.endsWith("G")) {
                multiplier = 1024 * 1024 * 1024;
                sizeStr = sizeStr.substring(0, sizeStr.length() - 1);
            } else if (sizeStr.endsWith("B")) {
                sizeStr = sizeStr.substring(0, sizeStr.length() - 1);
            }
            return (long) (Double.parseDouble(sizeStr) * multiplier);
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * 格式化文件大小
     */
    private String formatSize(long bytes) {
        if (bytes <= 0)
            return "0 B";
        String[] units = { "B", "KB", "MB", "GB", "TB" };
        int digitGroups = (int) (Math.log10(bytes) / Math.log10(1024));
        digitGroups = Math.min(digitGroups, units.length - 1);
        return String.format("%.2f %s", bytes / Math.pow(1024, digitGroups), units[digitGroups]);
    }
}
