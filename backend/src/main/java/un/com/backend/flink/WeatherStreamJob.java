package un.com.backend.flink;

import com.alibaba.fastjson.JSON;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.functions.FlatMapFunction;
import org.apache.flink.api.common.functions.MapFunction;
import org.apache.flink.api.common.serialization.SimpleStringSchema;
import org.apache.flink.api.java.utils.ParameterTool;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.datastream.SingleOutputStreamOperator;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.util.Collector;
import un.com.backend.flink.entity.WeatherAlertRecord;
import un.com.backend.flink.entity.WeatherDataRecord;
import un.com.backend.flink.sink.HBaseAlertSink;
import un.com.backend.flink.sink.HBaseRealtimeSink;

/**
 * Flink 气象实时流处理作业
 * 消费 Kafka 中的气象数据，分析并推送到 HBase
 */
public class WeatherStreamJob {

    public static void main(String[] args) throws Exception {
        // 1. 获取执行环境
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();

        // 允许通过命令行参数传入配置，如 --host localhost --zkQuorum localhost --kafkaBootstrap
        // localhost:9092
        ParameterTool params = ParameterTool.fromArgs(args);
        String host = params.get("host", "localhost");
        String zkQuorum = params.get("zkQuorum", "hbase");
        String zkPort = params.get("zkPort", "2181");
        String kafkaBootstrap = params.get("kafkaBootstrap", host + ":9092");

        System.out.println("====== Starting Flink WeatherStreamJob ======");
        System.out.println("Kafka Bootstrap Servers: " + kafkaBootstrap);
        System.out.println("ZooKeeper Quorum: " + zkQuorum + ":" + zkPort);
        System.out.println("=============================================");

        // 2. 配置 Kafka 数据源
        KafkaSource<String> kafkaSource = KafkaSource.<String>builder()
                .setBootstrapServers(kafkaBootstrap)
                .setTopics("weather-stream")
                .setGroupId("flink-weather-group")
                .setStartingOffsets(OffsetsInitializer.latest())
                .setValueOnlyDeserializer(new SimpleStringSchema())
                .build();

        // 3. 从 Kafka 读取数据流
        DataStream<String> kafkaStream = env.fromSource(
                kafkaSource,
                WatermarkStrategy.noWatermarks(),
                "Kafka-Weather-Source");

        // 4. 解析 JSON 数据，过滤脏数据
        SingleOutputStreamOperator<WeatherDataRecord> parsedStream = kafkaStream.flatMap(
                new FlatMapFunction<String, WeatherDataRecord>() {
                    @Override
                    public void flatMap(String value, Collector<WeatherDataRecord> out) {
                        try {
                            WeatherDataRecord record = JSON.parseObject(value, WeatherDataRecord.class);
                            if (record != null && record.getStationId() != null) {
                                out.collect(record);
                            }
                        } catch (Exception e) {
                            System.err.println("JSON 解析异常: " + value + ", Error: " + e.getMessage());
                        }
                    }
                }).name("Parse-JSON-To-Record");

        // 5. 实时观测数据直接写入 HBase 实时表 (weather_realtime)
        parsedStream.addSink(new HBaseRealtimeSink(zkQuorum, zkPort))
                .name("HBase-Realtime-Sink");

        // 6. 进行异常/极端天气检测并生成告警数据
        // 告警规则：温度 > 40°C（高温告警），温度 < -20°C（低温告警），风速 > 20 m/s（大风告警）
        DataStream<WeatherAlertRecord> alertStream = parsedStream.flatMap(
                new FlatMapFunction<WeatherDataRecord, WeatherAlertRecord>() {
                    @Override
                    public void flatMap(WeatherDataRecord record, Collector<WeatherAlertRecord> out) {
                        // 1) 检测大风
                        if (record.getWindSpeed() != null && record.getWindSpeed() >= 20.0) {
                            String message = String.format("站点 %s [%s] 检测到大风，当前风速 %.1f m/s (风力等级已达大风以上级别)!",
                                    record.getStationId(), record.getCityName(), record.getWindSpeed());
                            out.collect(new WeatherAlertRecord(
                                    record.getStationId(),
                                    record.getCityName(),
                                    record.getTimestamp(),
                                    "大风告警",
                                    record.getWindSpeed(),
                                    message));
                        }
                        // 2) 检测高温
                        if (record.getTemperature() != null && record.getTemperature() >= 40.0) {
                            String message = String.format("站点 %s [%s] 发生极端高温，当前气温达 %.1f °C!",
                                    record.getStationId(), record.getCityName(), record.getTemperature());
                            out.collect(new WeatherAlertRecord(
                                    record.getStationId(),
                                    record.getCityName(),
                                    record.getTimestamp(),
                                    "高温告警",
                                    record.getTemperature(),
                                    message));
                        }
                        // 3) 检测低温
                        if (record.getTemperature() != null && record.getTemperature() <= -20.0) {
                            String message = String.format("站点 %s [%s] 发生极端严寒，当前气温低至 %.1f °C!",
                                    record.getStationId(), record.getCityName(), record.getTemperature());
                            out.collect(new WeatherAlertRecord(
                                    record.getStationId(),
                                    record.getCityName(),
                                    record.getTimestamp(),
                                    "低温告警",
                                    record.getTemperature(),
                                    message));
                        }
                    }
                }).name("Extreme-Weather-Detector");

        // 7. 告警流写入 HBase 告警表 (weather_alerts)
        alertStream.addSink(new HBaseAlertSink(zkQuorum, zkPort))
                .name("HBase-Alert-Sink");

        // 8. 启动作业
        env.execute("Flink-Realtime-Weather-Monitor");
    }
}
