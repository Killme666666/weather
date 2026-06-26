package un.com.backend.flink.sink;

import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.*;
import org.apache.hadoop.hbase.util.Bytes;
import un.com.backend.flink.entity.WeatherDataRecord;

/**
 * Flink 写入 HBase 实时表 (weather_realtime) 的 Sink 自定义实现
 * RowKey 设计为 stationId，以保留各个气象站最新的一条观测状态
 */
public class HBaseRealtimeSink extends RichSinkFunction<WeatherDataRecord> {
    private static final long serialVersionUID = 1L;

    private final String zkQuorum;
    private final String zkPort;
    private Connection connection;
    private Table table;

    public HBaseRealtimeSink(String zkQuorum, String zkPort) {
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
        this.table = connection.getTable(TableName.valueOf("weather_realtime"));
    }

    @Override
    public void invoke(WeatherDataRecord record, Context context) throws Exception {
        if (record == null || record.getStationId() == null) {
            return;
        }

        // 使用 stationId 作为 RowKey
        Put put = new Put(Bytes.toBytes(record.getStationId()));
        byte[] family = Bytes.toBytes("cf");

        // 写入数据指标
        if (record.getCityName() != null) {
            put.addColumn(family, Bytes.toBytes("cityName"), Bytes.toBytes(record.getCityName()));
        }
        if (record.getTimestamp() != null) {
            put.addColumn(family, Bytes.toBytes("timestamp"), Bytes.toBytes(String.valueOf(record.getTimestamp())));
        }
        if (record.getTemperature() != null) {
            put.addColumn(family, Bytes.toBytes("temperature"), Bytes.toBytes(String.valueOf(record.getTemperature())));
        }
        if (record.getWindSpeed() != null) {
            put.addColumn(family, Bytes.toBytes("windSpeed"), Bytes.toBytes(String.valueOf(record.getWindSpeed())));
        }
        if (record.getHumidity() != null) {
            put.addColumn(family, Bytes.toBytes("humidity"), Bytes.toBytes(String.valueOf(record.getHumidity())));
        }
        if (record.getPressure() != null) {
            put.addColumn(family, Bytes.toBytes("pressure"), Bytes.toBytes(String.valueOf(record.getPressure())));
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
