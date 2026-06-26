package un.com.backend.flink.sink;

import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.*;
import org.apache.hadoop.hbase.util.Bytes;
import un.com.backend.flink.entity.WeatherAlertRecord;

/**
 * Flink 写入 HBase 告警表 (weather_alerts) 的 Sink 自定义实现
 * RowKey 设计为 (Long.MAX_VALUE - timestamp) + "_" + stationId，使得最新的告警记录自然排在最前面
 */
public class HBaseAlertSink extends RichSinkFunction<WeatherAlertRecord> {
    private static final long serialVersionUID = 1L;

    private final String zkQuorum;
    private final String zkPort;
    private Connection connection;
    private Table table;

    public HBaseAlertSink(String zkQuorum, String zkPort) {
        this.zkQuorum = zkQuorum;
        this.zkPort = zkPort;
    }

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        org.apache.hadoop.conf.Configuration conf = HBaseConfiguration.create();
        conf.set("hbase.zookeeper.quorum", zkQuorum);
        conf.set("hbase.zookeeper.property.clientPort", zkPort);

        this.connection = ConnectionFactory.createConnection(conf);
        this.table = connection.getTable(TableName.valueOf("weather_alerts"));
    }

    @Override
    public void invoke(WeatherAlertRecord record, Context context) throws Exception {
        if (record == null || record.getStationId() == null || record.getTimestamp() == null) {
            return;
        }

        // 使用 倒序时间戳_站点ID 作为 RowKey，方便快速扫描最新的告警
        long reverseTimestamp = Long.MAX_VALUE - record.getTimestamp();
        String rowKey = reverseTimestamp + "_" + record.getStationId();

        Put put = new Put(Bytes.toBytes(rowKey));
        byte[] family = Bytes.toBytes("cf");

        // 写入告警细节
        put.addColumn(family, Bytes.toBytes("stationId"), Bytes.toBytes(record.getStationId()));
        if (record.getCityName() != null) {
            put.addColumn(family, Bytes.toBytes("cityName"), Bytes.toBytes(record.getCityName()));
        }
        put.addColumn(family, Bytes.toBytes("timestamp"), Bytes.toBytes(String.valueOf(record.getTimestamp())));
        if (record.getAlertType() != null) {
            put.addColumn(family, Bytes.toBytes("alertType"), Bytes.toBytes(record.getAlertType()));
        }
        if (record.getAlertValue() != null) {
            put.addColumn(family, Bytes.toBytes("alertValue"), Bytes.toBytes(String.valueOf(record.getAlertValue())));
        }
        if (record.getMessage() != null) {
            put.addColumn(family, Bytes.toBytes("message"), Bytes.toBytes(record.getMessage()));
        }

        table.put(put);
    }

    @Override
    public void close() throws Exception {
        if (table != null) {
            table.close();
        }
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
        super.close();
    }
}
