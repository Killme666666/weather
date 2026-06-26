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

import java.time.Year;

/**
 * 和风天气台风数据采集器
 * 每10分钟轮询和风台风列表 API，写入 Kafka disaster.raw.typhoon
 * 注意：台风API是付费接口，免费订阅Key会收到403错误
 */
@Slf4j
@Component
public class QWeatherTyphoonCollector {

    @Value("${qweather.key}")
    private String qweatherKey;

    @Value("${qweather.host:api.qweather.com}")
    private String qweatherHost;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final RestTemplate restTemplate;

    /** 标记是否因权限不足而禁用 */
    private volatile boolean disabled = false;

    public QWeatherTyphoonCollector(KafkaTemplate<String, String> kafkaTemplate, RestTemplate restTemplate) {
        this.kafkaTemplate = kafkaTemplate;
        this.restTemplate = restTemplate;
    }

    @Scheduled(fixedDelay = 600_000)
    public void collect() {
        if (disabled) {
            return;
        }
        try {
            int year = Year.now().getValue();
            String apiUrl = "https://" + qweatherHost + "/v7/tropical/storm-list?year=" + year
                    + "&basin=NP&key=" + qweatherKey;
            String raw;
            try {
                raw = restTemplate.getForObject(apiUrl, String.class);
            } catch (org.springframework.web.client.HttpClientErrorException e) {
                // 检查是否是403权限错误
                if (e.getStatusCode().value() == 403) {
                    String body = e.getResponseBodyAsString();
                    if (body.contains("Security Restriction") || body.contains("\"status\":403")) {
                        log.warn("[Typhoon] 台风API为付费接口，当前Key无权限访问，已自动禁用采集。如需启用请升级和风天气订阅。");
                        disabled = true;
                        return;
                    }
                }
                throw e;
            }
            if (raw == null)
                return;

            JSONObject root = JSON.parseObject(raw);
            JSONArray storms = root.getJSONArray("storm");
            if (storms == null || storms.isEmpty()) {
                log.debug("[Typhoon] 当前无活跃台风");
                return;
            }

            for (int i = 0; i < storms.size(); i++) {
                JSONObject storm = storms.getJSONObject(i);
                String stormId = storm.getString("id");
                try {
                    String detailUrl = "https://" + qweatherHost + "/v7/tropical/storm-track?stormid=" + stormId
                            + "&key=" + qweatherKey;
                    String detailRaw = restTemplate.getForObject(detailUrl, String.class);
                    JSONObject detail = JSON.parseObject(detailRaw);

                    JSONObject msg = new JSONObject();
                    msg.put("storm", new JSONArray().fluentAdd(storm));
                    msg.put("now", detail.getJSONObject("now"));
                    msg.put("updateTime", detail.getString("updateTime"));
                    kafkaTemplate.send("disaster.raw.typhoon", msg.toJSONString());
                } catch (Exception e) {
                    log.warn("[Typhoon] 台风 {} 详情获取失败: {}", stormId, e.getMessage());
                    JSONObject msg = new JSONObject();
                    msg.put("storm", new JSONArray().fluentAdd(storm));
                    kafkaTemplate.send("disaster.raw.typhoon", msg.toJSONString());
                }
            }
            log.info("[Typhoon] 采集完成, 共 {} 个台风", storms.size());
        } catch (Exception e) {
            log.error("[Typhoon] 采集异常: {}", e.getMessage());
        }
    }
}
