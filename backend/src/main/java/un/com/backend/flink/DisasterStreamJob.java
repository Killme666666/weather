package un.com.backend.flink;

import com.alibaba.fastjson.JSON;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.serialization.SimpleStringSchema;
import org.apache.flink.api.java.utils.ParameterTool;
import org.apache.flink.connector.kafka.sink.KafkaRecordSerializationSchema;
import org.apache.flink.connector.kafka.sink.KafkaSink;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.CheckpointConfig;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import un.com.backend.flink.model.AlertEvent;
import un.com.backend.flink.model.DisasterEvent;
import un.com.backend.flink.operator.EarthquakeParserOperator;
import un.com.backend.flink.operator.TyphoonParserOperator;
import un.com.backend.flink.operator.WarningParserOperator;
import un.com.backend.flink.rule.EarthquakeRuleEngine;
import un.com.backend.flink.rule.TyphoonRuleEngine;
import un.com.backend.flink.rule.WeatherWarningRuleEngine;
import un.com.backend.flink.sink.HBaseDisasterAlertSink;
import un.com.backend.flink.sink.HBaseEventSink;

/**
 * 多灾种实时监控 Flink 流作业 —— 主编排类
 *
 * 架构（开发计划 M2 2.1）：
 * disaster.raw.earthquake → EarthquakeParserOperator ─┐
 * disaster.raw.weather.warning → WarningParserOperator ─┤→
 * DataStream<DisasterEvent>
 * disaster.raw.typhoon → TyphoonParserOperator ─┘
 * ↓
 * ┌─────────┴─────────┐
 * │ Rule Evaluation │
 * │ - EarthquakeEngine │
 * │ - TyphoonEngine │
 * │ - WeatherEngine │
 * └─────────┬─────────┘
 * ↓
 * Output: disaster.processed.event (HBase + Kafka)
 * disaster.alert.output (HBase + Kafka)
 */
public class DisasterStreamJob {

        public static void main(String[] args) throws Exception {
                // 1. 获取执行环境
                StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();

                // 参数解析
                ParameterTool params = ParameterTool.fromArgs(args);
                String host = params.get("host", "localhost");
                String zkQuorum = params.get("zkQuorum", host);
                String zkPort = params.get("zkPort", "2181");
                String kafkaBootstrap = params.get("kafkaBootstrap", host + ":9092");

                // 2. 配置 Checkpoint（符合开发计划 2.3）
                env.enableCheckpointing(60000);
                env.getCheckpointConfig().setMinPauseBetweenCheckpoints(30000);
                env.getCheckpointConfig().setCheckpointTimeout(600000);
                env.getCheckpointConfig().setExternalizedCheckpointCleanup(
                                CheckpointConfig.ExternalizedCheckpointCleanup.RETAIN_ON_CANCELLATION);

                System.out.println("====== Starting Flink DisasterStreamJob ======");
                System.out.println("Kafka Bootstrap: " + kafkaBootstrap);
                System.out.println("ZooKeeper: " + zkQuorum + ":" + zkPort);
                System.out.println("===============================================");

                // ================================================================
                // 3. Kafka 数据源（3 个 Raw Topic）
                // ================================================================

                // 3.1 地震原始数据源
                KafkaSource<String> earthquakeSource = KafkaSource.<String>builder()
                                .setBootstrapServers(kafkaBootstrap)
                                .setTopics("disaster.raw.earthquake")
                                .setGroupId("flink-disaster-earthquake-group")
                                .setStartingOffsets(OffsetsInitializer.latest())
                                .setValueOnlyDeserializer(new SimpleStringSchema())
                                .build();

                DataStream<String> earthquakeRawStream = env.fromSource(
                                earthquakeSource,
                                WatermarkStrategy.noWatermarks(),
                                "Kafka-Earthquake-Source");

                // 3.2 气象预警原始数据源
                KafkaSource<String> warningSource = KafkaSource.<String>builder()
                                .setBootstrapServers(kafkaBootstrap)
                                .setTopics("disaster.raw.weather.warning")
                                .setGroupId("flink-disaster-warning-group")
                                .setStartingOffsets(OffsetsInitializer.latest())
                                .setValueOnlyDeserializer(new SimpleStringSchema())
                                .build();

                DataStream<String> warningRawStream = env.fromSource(
                                warningSource,
                                WatermarkStrategy.noWatermarks(),
                                "Kafka-Warning-Source");

                // 3.3 台风原始数据源
                KafkaSource<String> typhoonSource = KafkaSource.<String>builder()
                                .setBootstrapServers(kafkaBootstrap)
                                .setTopics("disaster.raw.typhoon")
                                .setGroupId("flink-disaster-typhoon-group")
                                .setStartingOffsets(OffsetsInitializer.latest())
                                .setValueOnlyDeserializer(new SimpleStringSchema())
                                .build();

                DataStream<String> typhoonRawStream = env.fromSource(
                                typhoonSource,
                                WatermarkStrategy.noWatermarks(),
                                "Kafka-Typhoon-Source");

                // ================================================================
                // 4. 数据标准化算子
                // ================================================================

                DataStream<DisasterEvent> earthquakeEvents = earthquakeRawStream
                                .flatMap(new EarthquakeParserOperator())
                                .name("Earthquake-Standardizer");

                DataStream<DisasterEvent> warningEvents = warningRawStream
                                .flatMap(new WarningParserOperator())
                                .name("Warning-Standardizer");

                DataStream<DisasterEvent> typhoonEvents = typhoonRawStream
                                .flatMap(new TyphoonParserOperator())
                                .name("Typhoon-Standardizer");

                // 合并为统一事件流
                DataStream<DisasterEvent> allEvents = earthquakeEvents
                                .union(warningEvents)
                                .union(typhoonEvents);

                // ================================================================
                // 5. 输出标准化事件 → HBase disaster:event + Kafka disaster.processed.event
                // ================================================================

                allEvents.addSink(new HBaseEventSink(zkQuorum, zkPort))
                                .name("HBase-Event-Sink");

                // HDFS 归档：
                // 部署时取消注释，使用 hdfsBase 参数指定路径
                // 例如: StreamingFileSink.forRowFormat(...).withRollingPolicy(...)
                // 路径: hdfs://namenode:8020/disaster/events/

                // Kafka Sink: disaster.processed.event (JSON序列化)
                KafkaSink<String> processedEventSink = KafkaSink.<String>builder()
                                .setBootstrapServers(kafkaBootstrap)
                                .setRecordSerializer(KafkaRecordSerializationSchema.builder()
                                                .setTopic("disaster.processed.event")
                                                .setValueSerializationSchema(new SimpleStringSchema())
                                                .build())
                                .build();

                allEvents.map(event -> JSON.toJSONString(event))
                                .name("Event-To-JSON")
                                .sinkTo(processedEventSink)
                                .name("Kafka-Processed-Event-Sink");

                // ================================================================
                // 6. 规则引擎评估
                // ================================================================

                // 6.1 地震规则引擎：按经纬度网格 KeyBy
                DataStream<AlertEvent> earthquakeAlerts = allEvents
                                .filter(event -> "EARTHQUAKE".equals(event.getDisasterCategory()))
                                .keyBy(event -> {
                                        if (event.getLocation() != null) {
                                                double lat = event.getLocation().getLatitude() != null
                                                                ? event.getLocation().getLatitude()
                                                                : 0;
                                                double lng = event.getLocation().getLongitude() != null
                                                                ? event.getLocation().getLongitude()
                                                                : 0;
                                                // 0.5度网格
                                                return (int) (lat * 2) + "_" + (int) (lng * 2);
                                        }
                                        return "unknown";
                                })
                                .process(new EarthquakeRuleEngine())
                                .name("Earthquake-Rule-Engine");

                // 6.2 台风规则引擎：按台风 ID KeyBy
                DataStream<AlertEvent> typhoonAlerts = allEvents
                                .filter(event -> "TYPHOON".equals(event.getDisasterCategory()))
                                .keyBy(event -> event.getEventId() != null ? event.getEventId() : "unknown")
                                .process(new TyphoonRuleEngine())
                                .name("Typhoon-Rule-Engine");

                // 6.3 气象预警规则引擎：按 cityId + category KeyBy
                DataStream<AlertEvent> weatherAlerts = allEvents
                                .filter(event -> !"EARTHQUAKE".equals(event.getDisasterCategory())
                                                && !"TYPHOON".equals(event.getDisasterCategory()))
                                .keyBy(event -> {
                                        String cityId = event.getLocation() != null
                                                        && event.getLocation().getCity() != null
                                                                        ? event.getLocation().getCity()
                                                                        : "unknown";
                                        return cityId + "_" + event.getDisasterCategory();
                                })
                                .process(new WeatherWarningRuleEngine())
                                .name("Weather-Rule-Engine");

                // 合并所有告警
                DataStream<AlertEvent> allAlerts = earthquakeAlerts
                                .union(typhoonAlerts)
                                .union(weatherAlerts);

                // ================================================================
                // 7. 输出告警 → HBase disaster:alert + Kafka disaster.alert.output
                // ================================================================

                allAlerts.addSink(new HBaseDisasterAlertSink(zkQuorum, zkPort))
                                .name("HBase-Alert-Sink");

                // Kafka Sink: disaster.alert.output
                KafkaSink<String> alertOutputSink = KafkaSink.<String>builder()
                                .setBootstrapServers(kafkaBootstrap)
                                .setRecordSerializer(KafkaRecordSerializationSchema.builder()
                                                .setTopic("disaster.alert.output")
                                                .setValueSerializationSchema(new SimpleStringSchema())
                                                .build())
                                .build();

                allAlerts.map(alert -> JSON.toJSONString(alert))
                                .name("Alert-To-JSON")
                                .sinkTo(alertOutputSink)
                                .name("Kafka-Alert-Output-Sink");

                // ================================================================
                // 8. 执行
                // ================================================================
                env.execute("Disaster Monitoring Flink Job");
        }
}
