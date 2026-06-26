package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.ListTopicsResult;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.PartitionInfo;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import un.com.backend.dto.Result;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Kafka 统计接口
 */
@Slf4j
@RestController
@RequestMapping("/api/kafka")
@RequiredArgsConstructor
public class KafkaController {

    private final KafkaAdmin kafkaAdmin;

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id}")
    private String groupId;

    /**
     * 获取 Kafka 统计信息
     */
    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats() {
        Map<String, Object> stats = new HashMap<>();

        try (AdminClient adminClient = AdminClient.create(kafkaAdmin.getConfigurationProperties())) {
            // 获取所有 topic
            ListTopicsResult topicsResult = adminClient.listTopics();
            Set<String> topicNames = topicsResult.names().get(10, TimeUnit.SECONDS);

            List<Map<String, Object>> topicList = new ArrayList<>();

            for (String topicName : topicNames) {
                if (topicName.startsWith("__")) continue; // 跳过内部 topic

                Map<String, Object> topicInfo = new HashMap<>();
                topicInfo.put("name", topicName);

                try {
                    // 获取 topic 描述
                    Map<String, TopicDescription> descriptionMap = adminClient.describeTopics(
                            Collections.singleton(topicName)).all().get(10, TimeUnit.SECONDS);
                    TopicDescription description = descriptionMap.get(topicName);

                    if (description != null) {
                        topicInfo.put("partitions", description.partitions().size());
                    }

                    // 获取最新 offset
                    long totalMessages = 0;
                    try (KafkaConsumer<String, String> consumer = createConsumer()) {
                        List<PartitionInfo> partitionInfos = consumer.partitionsFor(topicName);
                        List<TopicPartition> partitions = new ArrayList<>();
                        for (PartitionInfo pi : partitionInfos) {
                            partitions.add(new TopicPartition(topicName, pi.partition()));
                        }

                        consumer.assign(partitions);
                        consumer.seekToEnd(partitions);

                        for (TopicPartition tp : partitions) {
                            totalMessages += consumer.position(tp);
                        }
                    }

                    topicInfo.put("messages", totalMessages);
                } catch (Exception e) {
                    log.warn("获取 topic {} 统计信息失败: {}", topicName, e.getMessage());
                    topicInfo.put("messages", 0);
                }

                topicList.add(topicInfo);
            }

            stats.put("topics", topicList);
            stats.put("brokerCount", adminClient.describeCluster().nodes().get(10, TimeUnit.SECONDS).size());

            return Result.success(stats);
        } catch (Exception e) {
            log.error("获取 Kafka 统计信息失败: {}", e.getMessage());
            stats.put("topics", Collections.emptyList());
            stats.put("error", e.getMessage());
            return Result.success(stats);
        }
    }

    private KafkaConsumer<String, String> createConsumer() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId + "-stats-" + System.currentTimeMillis());
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, "org.apache.kafka.common.serialization.StringDeserializer");
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, "org.apache.kafka.common.serialization.StringDeserializer");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
        return new KafkaConsumer<>(props);
    }
}
