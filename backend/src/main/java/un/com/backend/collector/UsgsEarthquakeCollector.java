package un.com.backend.collector;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * USGS 地震数据采集器
 * 每30秒轮询 USGS FDSN Event API，写入 Kafka disaster.raw.earthquake
 */
@Slf4j
@Component
public class UsgsEarthquakeCollector {

    private static final String USGS_API = "https://earthquake.usgs.gov/fdsnws/event/1/query?format=geojson&minmagnitude=4.5&orderby=time";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final RestTemplate restTemplate;

    public UsgsEarthquakeCollector(KafkaTemplate<String, String> kafkaTemplate, RestTemplate restTemplate) {
        this.kafkaTemplate = kafkaTemplate;
        this.restTemplate = restTemplate;
    }

    @Scheduled(fixedDelay = 30_000)
    public void collect() {
        try {
            String raw = restTemplate.getForObject(USGS_API, String.class);
            if (raw == null) return;

            JSONObject root = JSON.parseObject(raw);
            JSONArray features = root.getJSONArray("features");
            if (features == null || features.isEmpty()) return;

            for (int i = 0; i < features.size(); i++) {
                JSONObject feat = features.getJSONObject(i);
                JSONObject props = feat.getJSONObject("properties");
                if (props == null) continue;
                Double mag = props.getDouble("mag");
                if (mag == null || mag < 4.0) continue;

                JSONObject msg = new JSONObject();
                msg.put("type", "Earthquake");
                msg.put("properties", props);
                msg.put("geometry", feat.getJSONObject("geometry"));
                kafkaTemplate.send("disaster.raw.earthquake", msg.toJSONString());
            }
            log.info("[USGS] 采集完成, 发送 {} 条地震数据", features.size());
        } catch (Exception e) {
            log.error("[USGS] 采集异常: {}", e.getMessage());
        }
    }
}
