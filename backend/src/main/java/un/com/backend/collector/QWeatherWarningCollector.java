package un.com.backend.collector;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * 和风天气预警数据采集器
 * 每5分钟轮询和风天气预警 API，遍历监控区域，写入 Kafka disaster.raw.weather.warning
 */
@Slf4j
@Component
public class QWeatherWarningCollector {

    @Value("${qweather.key}")
    private String qweatherKey;

    @Value("${qweather.host:api.qweather.com}")
    private String qweatherHost;

    private static final String[] MONITOR_LOCATION_IDS = {
            "101010100", "101020100", "101270101", "101290101", "101230101",
            "101280101", "101140101", "101130101", "101160101", "101180101",
    };

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final RestTemplate restTemplate;

    public QWeatherWarningCollector(KafkaTemplate<String, String> kafkaTemplate, RestTemplate restTemplate) {
        this.kafkaTemplate = kafkaTemplate;
        this.restTemplate = restTemplate;
    }

    @Scheduled(fixedDelay = 300_000)
    public void collect() {
        int count = 0;
        for (String locationId : MONITOR_LOCATION_IDS) {
            try {
                String apiUrl = "https://" + qweatherHost + "/v7/warning/now?location=" + locationId
                        + "&key=" + qweatherKey;
                String raw = restTemplate.getForObject(apiUrl, String.class);
                if (raw == null)
                    continue;

                JSONObject root = JSON.parseObject(raw);
                JSONArray warnings = root.getJSONArray("warning");
                if (warnings == null || warnings.isEmpty())
                    continue;

                JSONObject msg = new JSONObject();
                msg.put("locationId", locationId);
                msg.put("warning", warnings);
                msg.put("updateTime", root.getString("updateTime"));
                kafkaTemplate.send("disaster.raw.weather.warning", msg.toJSONString());
                count += warnings.size();
            } catch (Exception e) {
                log.error("[QWeather] 城市 {} 采集异常: {}", locationId, e.getMessage());
            }
        }
        if (count > 0)
            log.info("[QWeather] 采集完成, 共 {} 条预警", count);
    }
}
