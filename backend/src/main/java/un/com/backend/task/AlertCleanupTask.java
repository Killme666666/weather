package un.com.backend.task;

import lombok.extern.slf4j.Slf4j;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.Delete;
import org.apache.hadoop.hbase.client.Result;
import org.apache.hadoop.hbase.client.ResultScanner;
import org.apache.hadoop.hbase.client.Scan;
import org.apache.hadoop.hbase.client.Table;
import org.apache.hadoop.hbase.util.Bytes;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时清理过期告警记录
 * 每日凌晨2点执行，扫描 disaster:alert 表中 status 为 CANCELLED 或过期时间超过30天的记录
 */
@Slf4j
@Component
public class AlertCleanupTask {

    @Autowired(required = false)
    private Connection hbaseConnection;

    private static final long TTL_30DAYS_MS = 30L * 24 * 3600 * 1000;

    /**
     * 每日凌晨 2:00 执行清理
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanupExpiredAlerts() {
        if (hbaseConnection == null) {
            log.warn("[清理] HBase 连接不可用，跳过清理");
            return;
        }

        log.info("[清理] 开始清理过期告警...");
        int deleted = 0;

        try (Table table = hbaseConnection.getTable(TableName.valueOf("disaster:alert"));
             ResultScanner scanner = table.getScanner(new Scan())) {

            long now = System.currentTimeMillis();
            byte[] family = Bytes.toBytes("info");

            for (Result r : scanner) {
                String status = getStr(r, family, "status");
                String updatedTime = getStr(r, family, "updatedTime");

                // 条件1: 已取消 (CANCELLED)
                // 条件2: 更新时间超过30天
                boolean shouldDelete = false;
                if ("CANCELLED".equals(status)) {
                    shouldDelete = true;
                } else if (updatedTime != null) {
                    try {
                        long t = java.time.ZonedDateTime.parse(updatedTime).toInstant().toEpochMilli();
                        if (now - t > TTL_30DAYS_MS) {
                            shouldDelete = true;
                        }
                    } catch (Exception ignored) {}
                }

                if (shouldDelete) {
                    table.delete(new Delete(r.getRow()));
                    deleted++;
                }
            }

            log.info("[清理] 完成，删除 {} 条过期告警", deleted);
        } catch (Exception e) {
            log.error("[清理] 失败: {}", e.getMessage());
        }
    }

    private String getStr(Result r, byte[] family, String col) {
        byte[] val = r.getValue(family, Bytes.toBytes(col));
        return val != null ? Bytes.toString(val) : null;
    }
}
