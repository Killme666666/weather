package un.com.backend.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * HBase 连接配置类（可选基础设施）
 *
 * ConnectionFactory.createConnection() 是惰性的——它立即返回，
 * 实际的 ZooKeeper 握手发生在第一次真正使用连接时（如 getAdmin()）。
 * 因此本 Bean 永远不会阻塞启动，即使虚拟机 HBase 暂时不可达。
 */
@Slf4j
@Configuration
public class HBaseConfig {

    @Value("${hbase.zookeeper.quorum:192.168.242.132}")
    private String zkQuorum;

    @Value("${hbase.zookeeper.property.clientPort:2181}")
    private String zkPort;

    @Bean
    public Connection hbaseConnection() {
        org.apache.hadoop.conf.Configuration config = HBaseConfiguration.create();
        config.set("hbase.zookeeper.quorum", zkQuorum);
        config.set("hbase.zookeeper.property.clientPort", zkPort);

        // 连接与重试配置（适配 Docker 环境）
        config.set("hbase.client.retries.number", "3");
        config.set("hbase.client.pause", "500");
        config.set("zookeeper.recovery.retry", "3");
        config.set("zookeeper.session.timeout", "15000");
        config.set("hbase.rpc.timeout", "15000");
        config.set("hbase.client.operation.timeout", "20000");
        config.set("hbase.client.scanner.timeout.period", "20000");
        config.set("hbase.client.ipc.pool.size", "3");
        // 强制 IPv4（避免 Windows localhost 解析为 ::1 导致的连接问题）
        System.setProperty("java.net.preferIPv4Stack", "true");

        try {
            // createConnection() 本身不阻塞，立即返回 Connection 对象
            Connection connection = ConnectionFactory.createConnection(config);
            log.info("[HBase] Connection 对象创建完毕 (ZK: {}:{})，实际连接将在首次使用时建立。", zkQuorum, zkPort);
            return connection;
        } catch (Exception e) {
            // 极少情况下 createConnection 本身失败，此处仅记录日志，不抛异常
            // 返回 null，由 HBaseService 负责处理 null connection 的降级逻辑
            log.error("[HBase] Connection 对象创建失败（这非常罕见），HBase 功能将不可用: {}", e.getMessage());
            return null;
        }
    }
}
