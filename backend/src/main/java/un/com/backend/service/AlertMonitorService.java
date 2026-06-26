package un.com.backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 预警监测服务 - 调用和风天气API进行实时监测
 */
@Slf4j
@Service
public class AlertMonitorService {

    @Value("${qweather.host}")
    private String apiHost;

    @Value("${qweather.key}")
    private String apiKey;

    @Autowired
    private EmailService emailService;

    @Autowired
    private AlertSubscriptionService subscriptionService;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    // 预警阈值配置
    private static final Map<String, Double> THRESHOLDS = new HashMap<>() {
        {
            put("HIGH_TEMP", 35.0); // 高温阈值 35°C
            put("LOW_TEMP", -10.0); // 低温阈值 -10°C
            put("HEAVY_RAIN", 50.0); // 暴雨阈值 50mm/h
            put("HEAVY_SNOW", 10.0); // 暴雪阈值 10mm/h
            put("STRONG_WIND", 60.0); // 大风阈值 60km/h
            put("AIR_POLLUTION", 200.0); // 空气污染阈值 AQI 200
        }
    };

    // 记录已发送的预警，避免重复通知
    private final Map<String, Long> sentAlerts = new ConcurrentHashMap<>();

    /**
     * 监测指定位置的预警情况
     */
    public Map<String, Object> checkAlert(String location, String alertType) {
        Map<String, Object> result = new HashMap<>();
        result.put("location", location);
        result.put("alertType", alertType);
        result.put("triggered", false);

        try {
            switch (alertType) {
                case "WEATHER_ALERT":
                    result = checkOfficialAlert(location);
                    break;
                case "HIGH_TEMP":
                case "LOW_TEMP":
                    result = checkTemperature(location, alertType);
                    break;
                case "HEAVY_RAIN":
                    result = checkRainfall(location);
                    break;
                case "STRONG_WIND":
                    result = checkWind(location);
                    break;
                case "TYPHOON":
                    result = checkTyphoon();
                    break;
                case "AIR_POLLUTION":
                    result = checkAirQuality(location);
                    break;
                default:
                    result.put("message", "不支持的预警类型");
            }
        } catch (Exception e) {
            log.error("[AlertMonitor] 监测失败: {}", e.getMessage());
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 检查官方天气预警
     */
    private Map<String, Object> checkOfficialAlert(String location) {
        Map<String, Object> result = new HashMap<>();
        result.put("alertType", "WEATHER_ALERT");

        String[] coords = location.split(",");
        String url = String.format("%s/weatheralert/v1/current/%s/%s?key=%s",
                apiHost, coords[1], coords[0], apiKey);

        try {
            String response = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(response);

            if ("200".equals(root.path("code").asText())) {
                JsonNode alerts = root.path("alerts");
                if (alerts.isArray() && alerts.size() > 0) {
                    result.put("triggered", true);
                    result.put("count", alerts.size());
                    List<Map<String, String>> alertList = new ArrayList<>();
                    for (JsonNode alert : alerts) {
                        Map<String, String> alertInfo = new HashMap<>();
                        alertInfo.put("title", alert.path("headline").asText());
                        alertInfo.put("type", alert.path("eventType").path("name").asText());
                        alertInfo.put("level", alert.path("severity").asText());
                        alertList.add(alertInfo);
                    }
                    result.put("alerts", alertList);
                    result.put("message", "检测到 " + alerts.size() + " 条官方预警");
                } else {
                    result.put("triggered", false);
                    result.put("message", "当前无官方预警");
                }
            }
        } catch (Exception e) {
            result.put("error", "查询失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 检查温度预警
     */
    private Map<String, Object> checkTemperature(String location, String alertType) {
        Map<String, Object> result = new HashMap<>();
        result.put("alertType", alertType);

        String url = String.format("%s/v7/weather/now?location=%s&key=%s", apiHost, location, apiKey);

        try {
            String response = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(response);

            if ("200".equals(root.path("code").asText())) {
                double temp = root.path("now").path("temp").asDouble();
                double threshold = THRESHOLDS.get(alertType);
                boolean triggered = "HIGH_TEMP".equals(alertType) ? temp >= threshold : temp <= threshold;

                result.put("triggered", triggered);
                result.put("currentValue", temp);
                result.put("threshold", threshold);
                result.put("unit", "°C");

                if (triggered) {
                    String level = calculateLevel(temp, threshold, "HIGH_TEMP".equals(alertType));
                    result.put("level", level);
                    result.put("message", String.format("当前温度 %.1f°C，已超过阈值 %.1f°C", temp, threshold));
                } else {
                    result.put("message", String.format("当前温度 %.1f°C，未触发预警", temp));
                }
            }
        } catch (Exception e) {
            result.put("error", "查询失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 检查降雨预警
     */
    private Map<String, Object> checkRainfall(String location) {
        Map<String, Object> result = new HashMap<>();
        result.put("alertType", "HEAVY_RAIN");

        String url = String.format("%s/v7/weather/now?location=%s&key=%s", apiHost, location, apiKey);

        try {
            String response = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(response);

            if ("200".equals(root.path("code").asText())) {
                double precip = root.path("now").path("precip").asDouble();
                double threshold = THRESHOLDS.get("HEAVY_RAIN");
                boolean triggered = precip >= threshold;

                result.put("triggered", triggered);
                result.put("currentValue", precip);
                result.put("threshold", threshold);
                result.put("unit", "mm");

                if (triggered) {
                    String level = calculateLevel(precip, threshold, true);
                    result.put("level", level);
                    result.put("message", String.format("当前降水量 %.1fmm，已达暴雨标准", precip));
                } else {
                    result.put("message", String.format("当前降水量 %.1fmm，未达暴雨标准", precip));
                }
            }
        } catch (Exception e) {
            result.put("error", "查询失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 检查大风预警
     */
    private Map<String, Object> checkWind(String location) {
        Map<String, Object> result = new HashMap<>();
        result.put("alertType", "STRONG_WIND");

        String url = String.format("%s/v7/weather/now?location=%s&key=%s", apiHost, location, apiKey);

        try {
            String response = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(response);

            if ("200".equals(root.path("code").asText())) {
                double windSpeed = root.path("now").path("windSpeed").asDouble();
                double threshold = THRESHOLDS.get("STRONG_WIND");
                boolean triggered = windSpeed >= threshold;

                result.put("triggered", triggered);
                result.put("currentValue", windSpeed);
                result.put("threshold", threshold);
                result.put("unit", "km/h");
                result.put("windDir", root.path("now").path("windDir").asText());

                if (triggered) {
                    String level = calculateLevel(windSpeed, threshold, true);
                    result.put("level", level);
                    result.put("message", String.format("当前风速 %.1fkm/h，已达大风标准", windSpeed));
                } else {
                    result.put("message", String.format("当前风速 %.1fkm/h，未达大风标准", windSpeed));
                }
            }
        } catch (Exception e) {
            result.put("error", "查询失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 检查台风
     */
    private Map<String, Object> checkTyphoon() {
        Map<String, Object> result = new HashMap<>();
        result.put("alertType", "TYPHOON");

        String url = String.format("%s/v7/tropical/storm-list?basin=NP&year=2026&key=%s", apiHost, apiKey);

        try {
            String response = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(response);

            if ("200".equals(root.path("code").asText())) {
                JsonNode storms = root.path("storm");
                boolean hasActive = false;
                List<Map<String, String>> activeStorms = new ArrayList<>();

                if (storms.isArray()) {
                    for (JsonNode storm : storms) {
                        if (storm.path("isActive").asInt() == 1) {
                            hasActive = true;
                            Map<String, String> stormInfo = new HashMap<>();
                            stormInfo.put("id", storm.path("id").asText());
                            stormInfo.put("name", storm.path("name").asText());
                            activeStorms.add(stormInfo);
                        }
                    }
                }

                result.put("triggered", hasActive);
                if (hasActive) {
                    result.put("storms", activeStorms);
                    result.put("message", "检测到 " + activeStorms.size() + " 个活跃台风");
                } else {
                    result.put("message", "当前无活跃台风");
                }
            }
        } catch (Exception e) {
            result.put("error", "查询失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 检查空气质量
     */
    private Map<String, Object> checkAirQuality(String location) {
        Map<String, Object> result = new HashMap<>();
        result.put("alertType", "AIR_POLLUTION");

        String[] coords = location.split(",");
        String url = String.format("%s/airquality/v1/current/%s/%s?key=%s",
                apiHost, coords[1], coords[0], apiKey);

        try {
            String response = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(response);

            if ("200".equals(root.path("code").asText())) {
                JsonNode indexes = root.path("indexes");
                if (indexes.isArray() && indexes.size() > 0) {
                    // 使用中国标准 AQI
                    JsonNode qaqi = indexes.get(0);
                    double aqi = qaqi.path("aqi").asDouble();
                    String category = qaqi.path("category").asText();
                    double threshold = THRESHOLDS.get("AIR_POLLUTION");
                    boolean triggered = aqi >= threshold;

                    result.put("triggered", triggered);
                    result.put("currentValue", aqi);
                    result.put("threshold", threshold);
                    result.put("category", category);

                    if (triggered) {
                        String level = calculateLevel(aqi, threshold, true);
                        result.put("level", level);
                        result.put("message", String.format("当前AQI %.0f，等级：%s", aqi, category));
                    } else {
                        result.put("message", String.format("当前AQI %.0f，等级：%s", aqi, category));
                    }
                }
            }
        } catch (Exception e) {
            result.put("error", "查询失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 计算预警等级
     */
    private String calculateLevel(double value, double threshold, boolean isHigher) {
        double ratio = isHigher ? value / threshold : threshold / value;
        if (ratio >= 2.0)
            return "RED";
        if (ratio >= 1.5)
            return "ORANGE";
        if (ratio >= 1.2)
            return "YELLOW";
        return "BLUE";
    }

    /**
     * 发送预警通知邮件
     * 
     * @param cityName 城市名称，用于辅助匹配订阅
     * @param province 省份名称，用于区分同名城市
     * @param adm2     上级行政区，用于区分同名城市
     */
    public void sendAlertNotification(String location, String locationName, String alertType,
            Map<String, Object> alertResult, String cityName, String province, String adm2) {
        if (!Boolean.TRUE.equals(alertResult.get("triggered"))) {
            return;
        }

        String level = String.valueOf(alertResult.getOrDefault("level", "YELLOW"));

        // 获取订阅用户（支持城市名、省市和等级匹配）
        List<String> subscriberEmails = subscriptionService.getSubscriberEmails(location, alertType, level, cityName,
                province, adm2);
        if (subscriberEmails.isEmpty()) {
            log.info("[AlertMonitor] 区域 {} 无订阅用户", locationName);
            return;
        }

        String typeName = getAlertTypeName(alertType);
        String message = String.valueOf(alertResult.getOrDefault("message", ""));

        String subject = String.format("【%s%s预警】%s", levelName(level), typeName, locationName);
        String content = buildAlertEmailContent(locationName, typeName, levelName(level), message, alertResult);

        for (String email : subscriberEmails) {
            try {
                emailService.sendAlertNotification(email, subject, content);
                log.info("[AlertMonitor] 预警邮件已发送至: {}", email);
            } catch (Exception e) {
                log.error("[AlertMonitor] 邮件发送失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 兼容旧调用（无省市信息）
     */
    public void sendAlertNotification(String location, String locationName, String alertType,
            Map<String, Object> alertResult, String cityName) {
        sendAlertNotification(location, locationName, alertType, alertResult, cityName, null, null);
    }

    private String levelName(String level) {
        switch (level) {
            case "RED":
                return "红色";
            case "ORANGE":
                return "橙色";
            case "YELLOW":
                return "黄色";
            case "BLUE":
                return "蓝色";
            default:
                return "";
        }
    }

    private String getAlertTypeName(String type) {
        switch (type) {
            case "WEATHER_ALERT":
                return "天气";
            case "HIGH_TEMP":
                return "高温";
            case "LOW_TEMP":
                return "低温";
            case "HEAVY_RAIN":
                return "暴雨";
            case "HEAVY_SNOW":
                return "暴雪";
            case "STRONG_WIND":
                return "大风";
            case "TYPHOON":
                return "台风";
            case "AIR_POLLUTION":
                return "空气污染";
            default:
                return type;
        }
    }

    private String buildAlertEmailContent(String location, String typeName, String level,
            String message, Map<String, Object> data) {
        return String.format(
                "<div style=\"font-family: sans-serif; max-width: 600px; margin: 0 auto;\">" +
                        "<div style=\"background: linear-gradient(135deg, #667eea 0%%, #764ba2 100%%); padding: 20px; border-radius: 10px 10px 0 0;\">"
                        +
                        "<h2 style=\"color: white; margin: 0;\">气象预警通知</h2>" +
                        "</div>" +
                        "<div style=\"background: #f8f9fa; padding: 20px; border: 1px solid #e9ecef;\">" +
                        "<p><strong>监测区域：</strong>%s</p>" +
                        "<p><strong>预警类型：</strong>%s预警</p>" +
                        "<p><strong>预警等级：</strong><span style=\"color: %s; font-weight: bold;\">%s</span></p>" +
                        "<p><strong>预警详情：</strong>%s</p>" +
                        "<hr style=\"border: none; border-top: 1px solid #e9ecef;\">" +
                        "<p style=\"color: #666; font-size: 12px;\">请及时关注天气变化，做好防范措施。</p>" +
                        "</div>" +
                        "<div style=\"background: #343a40; padding: 10px; border-radius: 0 0 10px 10px; text-align: center;\">"
                        +
                        "<p style=\"color: #adb5bd; margin: 0; font-size: 12px;\">气象监测预警系统</p>" +
                        "</div>" +
                        "</div>",
                location, typeName, levelColor(level), level, message);
    }

    private String levelColor(String level) {
        switch (level) {
            case "RED":
                return "#ff4d4f";
            case "ORANGE":
                return "#fa8c16";
            case "YELLOW":
                return "#fadb14";
            case "BLUE":
                return "#1890ff";
            default:
                return "#666";
        }
    }
}
