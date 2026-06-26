package un.com.backend.service;

import com.alibaba.fastjson.JSONObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import un.com.backend.entity.User;
import un.com.backend.entity.UserAlertSubscription;
import un.com.backend.repository.AlertSubscriptionRepository;
import un.com.backend.repository.UserRepository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 预警邮件通知服务
 * 定时扫描所有开启邮件通知的订阅，当监测到符合条件的预警时发送邮件通知
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertNotifyService {

    private final AlertSubscriptionRepository subRepo;
    private final UserRepository userRepository;
    private final QWeatherService qWeatherService;
    private final DisasterDataService disasterDataService;
    private final EmailService emailService;

    /**
     * 每 5 分钟扫描一次预警
     */
    @Scheduled(fixedRate = 300000, initialDelay = 60000)
    public void checkAndNotify() {
        List<UserAlertSubscription> subs = subRepo.findByEnabledTrue();
        if (subs.isEmpty())
            return;

        // 只处理开启了邮件通知的订阅
        List<UserAlertSubscription> notifySubs = new ArrayList<>();
        for (UserAlertSubscription sub : subs) {
            if (Boolean.TRUE.equals(sub.getEmailNotify())) {
                notifySubs.add(sub);
            }
        }
        if (notifySubs.isEmpty())
            return;

        log.info("[AlertNotify] 开始扫描 {} 个邮件订阅", notifySubs.size());

        for (UserAlertSubscription sub : notifySubs) {
            try {
                checkSubscription(sub);
            } catch (Exception e) {
                log.error("[AlertNotify] 检查订阅 {} 失败: {}", sub.getId(), e.getMessage());
            }
        }
    }

    private void checkSubscription(UserAlertSubscription sub) {
        // 冷却期：同一订阅 30 分钟内不重复通知
        if (sub.getLastTriggeredAt() != null &&
                sub.getLastTriggeredAt().isAfter(LocalDateTime.now().minusMinutes(30))) {
            return;
        }

        String alertType = sub.getAlertType();
        List<String> matchedAlerts = new ArrayList<>();

        switch (alertType) {
            case "EARTHQUAKE":
                matchedAlerts = checkEarthquake(sub);
                break;
            case "WARNING":
                matchedAlerts = checkWeatherWarning(sub);
                break;
            case "TYPHOON":
                matchedAlerts = checkTyphoon(sub);
                break;
            default:
                log.debug("[AlertNotify] 未知订阅类型: {}", alertType);
                return;
        }

        if (!matchedAlerts.isEmpty()) {
            sendNotification(sub, matchedAlerts);
            sub.setLastTriggeredAt(LocalDateTime.now());
            subRepo.save(sub);
        }
    }

    /** 检查地震预警 */
    private List<String> checkEarthquake(UserAlertSubscription sub) {
        List<String> alerts = new ArrayList<>();
        Double minMag = sub.getMagnitudeThreshold() != null ? sub.getMagnitudeThreshold() : 4.0;
        Double lat = sub.getLatitude();
        Double lng = sub.getLongitude();
        Double radiusKm = sub.getRadiusKm() != null ? sub.getRadiusKm() : 500.0;

        try {
            List<Map<String, Object>> quakes = disasterDataService.fetchEarthquakes(minMag);
            for (Map<String, Object> q : quakes) {
                Map<String, Object> props = (Map<String, Object>) q.get("properties");
                if (props == null)
                    continue;

                double mag = props.get("mag") != null ? ((Number) props.get("mag")).doubleValue() : 0;
                if (mag < minMag)
                    continue;

                // 如果设置了经纬度，检查距离
                if (lat != null && lng != null) {
                    List<Double> coords = (List<Double>) ((Map<String, Object>) q.get("geometry")).get("coordinates");
                    if (coords != null && coords.size() >= 2) {
                        double dist = haversineKm(lat, lng, coords.get(1), coords.get(0));
                        if (dist > radiusKm)
                            continue;
                    }
                }

                String place = (String) props.get("place");
                alerts.add(String.format("地震 M%.1f - %s", mag, place != null ? place : "未知位置"));
            }
        } catch (Exception e) {
            log.warn("[AlertNotify] 检查地震失败: {}", e.getMessage());
        }

        return alerts;
    }

    /** 检查气象预警 */
    private List<String> checkWeatherWarning(UserAlertSubscription sub) {
        List<String> alerts = new ArrayList<>();
        Double lat = sub.getLatitude();
        Double lng = sub.getLongitude();

        if (lat == null || lng == null)
            return alerts;

        try {
            JSONObject result = qWeatherService.weatherAlert(lat, lng);
            if (result == null)
                return alerts;

            // 和风天气预警 API 返回格式
            com.alibaba.fastjson.JSONArray warningArr = result.getJSONArray("warning");
            if (warningArr == null || warningArr.isEmpty())
                return alerts;

            String severityFilter = sub.getSeverityThreshold();
            for (int i = 0; i < warningArr.size(); i++) {
                JSONObject w = warningArr.getJSONObject(i);
                String severity = w.getString("severity");
                String title = w.getString("title");
                String typeName = w.getString("typeName");

                // 如果设置了等级过滤
                if (severityFilter != null && !severityFilter.isEmpty()) {
                    int filterLevel = severityLevel(severityFilter);
                    int alertLevel = severityLevel(severity);
                    if (alertLevel < filterLevel)
                        continue;
                }

                alerts.add(String.format("%s%s - %s",
                        severity != null ? "[" + severity + "]" : "",
                        typeName != null ? typeName : "气象预警",
                        title != null ? title : "请注意防范"));
            }
        } catch (Exception e) {
            log.warn("[AlertNotify] 检查气象预警失败: {}", e.getMessage());
        }

        return alerts;
    }

    /** 检查台风 */
    private List<String> checkTyphoon(UserAlertSubscription sub) {
        List<String> alerts = new ArrayList<>();
        Double windThreshold = sub.getWindThreshold() != null ? sub.getWindThreshold() : 24.5;

        try {
            // 从 DisasterDataService 获取活跃台风
            List<Map<String, Object>> typhoons = disasterDataService.fetchActiveTyphoons();
            if (typhoons == null)
                return alerts;

            for (Map<String, Object> t : typhoons) {
                Map<String, Object> metrics = (Map<String, Object>) t.get("metrics");
                if (metrics == null)
                    continue;

                double windSpeed = metrics.get("windSpeed") != null
                        ? ((Number) metrics.get("windSpeed")).doubleValue()
                        : 0;
                if (windSpeed < windThreshold)
                    continue;

                String name = (String) t.get("disasterName");
                alerts.add(String.format("台风 %s - 风速 %.1f m/s", name != null ? name : "未命名", windSpeed));
            }
        } catch (Exception e) {
            log.warn("[AlertNotify] 检查台风失败: {}", e.getMessage());
        }

        return alerts;
    }

    /** 发送邮件通知 */
    private void sendNotification(UserAlertSubscription sub, List<String> alerts) {
        User user = userRepository.findById(sub.getUserId()).orElse(null);
        if (user == null)
            return;

        String email = user.getEmail();
        if (email == null || email.contains("placeholder.com"))
            return;

        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        StringBuilder alertListHtml = new StringBuilder();
        for (String alert : alerts) {
            alertListHtml.append("<li style='padding:8px 0;border-bottom:1px solid #eee;color:#333;'>")
                    .append(escapeHtml(alert))
                    .append("</li>");
        }

        String html = "<div style='max-width:600px;margin:20px auto;font-family:\"Segoe UI\",sans-serif;"
                + "border:1px solid #e0e0e0;border-radius:12px;overflow:hidden;"
                + "box-shadow:0 4px 15px rgba(0,0,0,0.05);'>"
                + "<div style='background:linear-gradient(135deg,#e74c3c 0%,#c0392b 100%);padding:24px;text-align:center;'>"
                + "<h1 style='color:#fff;margin:0;font-size:20px;'>&#9888;&#65039; 气象预警通知</h1>"
                + "</div>"
                + "<div style='padding:24px;background:#fff;'>"
                + "<p style='color:#333;font-size:15px;'>您好，" + escapeHtml(user.getUsername()) + "：</p>"
                + "<p style='color:#666;font-size:14px;'>您订阅的监控区域 <strong>"
                + escapeHtml(sub.getName()) + "</strong> 检测到以下预警：</p>"
                + "<ul style='list-style:none;padding:0;margin:16px 0;'>"
                + alertListHtml
                + "</ul>"
                + "<p style='color:#999;font-size:12px;margin-top:20px;'>检测时间：" + now
                + " | 订阅类型：" + escapeHtml(sub.getAlertType()) + "</p>"
                + "</div>"
                + "<div style='background:#f8f8f8;padding:16px;text-align:center;border-top:1px solid #eee;'>"
                + "<p style='color:#bbb;font-size:11px;margin:0;'>此邮件由气象监测平台自动发送，请勿直接回复。</p>"
                + "</div></div>";

        try {
            emailService.sendAlertNotification(email, "【气象预警】" + sub.getName() + " 检测到 " + alerts.size() + " 条预警",
                    html);
            log.info("[AlertNotify] 已发送预警邮件给 {} (订阅: {})", email, sub.getName());
        } catch (Exception e) {
            log.error("[AlertNotify] 发送邮件失败: {}", e.getMessage());
        }
    }

    /** 等级转数值 (用于比较) */
    private int severityLevel(String severity) {
        if (severity == null)
            return 0;
        switch (severity.toUpperCase()) {
            case "RED":
                return 4;
            case "ORANGE":
                return 3;
            case "YELLOW":
                return 2;
            case "BLUE":
                return 1;
            default:
                return 0;
        }
    }

    /** Haversine 公式计算两点距离 (km) */
    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                        * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private String escapeHtml(String text) {
        if (text == null)
            return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
