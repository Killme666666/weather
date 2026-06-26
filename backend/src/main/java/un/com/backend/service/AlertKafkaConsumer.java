package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import un.com.backend.websocket.AlertWebSocketHandler;

/**
 * Kafka 告警消费者 → WebSocket 广播
 * 消费 disaster.alert.output 中的告警消息，通过 WebSocket 推送给前端
 */
@Slf4j
@Service
public class AlertKafkaConsumer {

    @Autowired
    private AlertWebSocketHandler webSocketHandler;

    @KafkaListener(topics = "disaster.alert.output", groupId = "backend-alert-consumer")
    public void onAlert(ConsumerRecord<String, String> record) {
        try {
            JSONObject alert = JSON.parseObject(record.value());
            if (alert == null) return;

            String status = alert.getString("status");
            String type;
            if ("CANCELLED".equals(status)) {
                type = "ALERT_CANCEL";
            } else if (alert.getString("updatedTime") != null
                    && !alert.getString("updatedTime").equals(alert.getString("alertTime"))) {
                type = "ALERT_UPDATE";
            } else {
                type = "ALERT_NEW";
            }

            webSocketHandler.broadcast(type, alert);
            log.info("[Kafka→WS] {} - {}", type, alert.getString("title"));
        } catch (Exception e) {
            log.error("[Kafka→WS] 解析失败: {}", e.getMessage());
        }
    }
}
