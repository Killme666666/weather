package un.com.backend.flink.rule;

import org.apache.flink.api.common.state.ValueState;
import org.apache.flink.api.common.state.ValueStateDescriptor;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.util.Collector;
import un.com.backend.flink.model.AlertEvent;
import un.com.backend.flink.model.DisasterEvent;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * 地震规则引擎 - 基于 Flink KeyedProcessFunction
 *
 * Key: 经纬度网格 hash（0.5度一格），用于余震关联判断
 *
 * 规则1 - 强震立即告警: magnitude >= 7.0 → RED
 * 规则2 - 破坏性地震: 6.0 <= mag < 7.0, depth <= 70km → ORANGE（depth <= 20km 升级 RED）
 * 规则3 - 余震降级: 与主震时间差 <= 7天, 距离 <= 100km, 震级 <= 主震-0.5
 * 规则4 - 海啸风险: mag >= 6.5, depth <= 30km, 沿海/海域
 *
 * 状态存储：主震信息（用于余震判断）
 */
public class EarthquakeRuleEngine extends KeyedProcessFunction<String, DisasterEvent, AlertEvent> {
    private static final long serialVersionUID = 1L;

    /** 主震状态：保存最近一次大震信息用于余震判断 */
    private ValueState<MainShockState> mainShockState;

    /** 中国沿海省份/地区关键词（简陋版，实际生产应接入海岸线数据库） */
    private static final String[] COASTAL_REGIONS = {
            "海南", "广东", "福建", "浙江", "上海", "江苏", "山东", "天津", "河北", "辽宁",
            "广西", "台湾", "香港", "澳门", "渤海", "黄海", "东海", "南海", "台湾海峡", "巴士海峡",
            "Japan", "Philippines", "Indonesia", "海", "湾", "coast", "offshore", "island"
    };

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        ValueStateDescriptor<MainShockState> descriptor =
                new ValueStateDescriptor<>("main-shock-state", MainShockState.class);
        mainShockState = getRuntimeContext().getState(descriptor);
    }

    @Override
    public void processElement(DisasterEvent event, Context ctx, Collector<AlertEvent> out) throws Exception {
        if (!"EARTHQUAKE".equals(event.getDisasterCategory())) return;

        Double magnitude = event.getMetrics() != null ? event.getMetrics().getMagnitude() : null;
        Double depth = event.getMetrics() != null ? event.getMetrics().getDepth() : null;
        if (magnitude == null) return;

        // 规则1：强震立即告警
        if (magnitude >= 7.0) {
            AlertEvent alert = buildAlert(event, "RED", 1, "强震预警",
                    buildEarthquakeTitle(event), buildEarthquakeMessage(event, true),
                    "启动一级应急响应");
            // 保存主震状态
            MainShockState ms = new MainShockState();
            ms.eventId = event.getEventId();
            ms.magnitude = magnitude;
            ms.depth = depth != null ? depth : 0.0;
            ms.latitude = event.getLocation() != null ? event.getLocation().getLatitude() : 0.0;
            ms.longitude = event.getLocation() != null ? event.getLocation().getLongitude() : 0.0;
            ms.occurrenceTime = event.getOccurrenceTime();
            mainShockState.update(ms);
            out.collect(alert);
            return;
        }

        // 规则2：破坏性地震
        if (magnitude >= 6.0 && depth != null && depth <= 70.0) {
            String severity = depth <= 20.0 ? "RED" : "ORANGE";
            int level = depth <= 20.0 ? 1 : 2;
            String alertType = depth <= 20.0 ? "强震预警" : "破坏性地震预警";
            String suggestion = depth <= 20.0 ? "启动二级应急响应" : "启动三级应急响应";

            AlertEvent alert = buildAlert(event, severity, level, alertType,
                    buildEarthquakeTitle(event), buildEarthquakeMessage(event, false),
                    suggestion);

            // 保存为主震（用于余震判断）
            MainShockState ms = new MainShockState();
            ms.eventId = event.getEventId();
            ms.magnitude = magnitude;
            ms.depth = depth;
            ms.latitude = event.getLocation() != null ? event.getLocation().getLatitude() : 0.0;
            ms.longitude = event.getLocation() != null ? event.getLocation().getLongitude() : 0.0;
            ms.occurrenceTime = event.getOccurrenceTime();
            mainShockState.update(ms);
            out.collect(alert);
            return;
        }

        // 规则3：余震降级
        MainShockState ms = mainShockState.value();
        if (ms != null && ms.magnitude != null) {
            long timeDiffHours = computeTimeDiffHours(event.getOccurrenceTime(), ms.occurrenceTime);
            double distanceKm = computeDistance(
                    event.getLocation() != null ? event.getLocation().getLatitude() : 0.0,
                    event.getLocation() != null ? event.getLocation().getLongitude() : 0.0,
                    ms.latitude, ms.longitude);

            // 余震条件：时间差 <= 7天、距离 <= 100km、震级 <= 主震-0.5
            if (timeDiffHours <= 168 && distanceKm <= 100.0 && magnitude <= ms.magnitude - 0.5) {
                // 余震降级：原应产生告警的则降一级
                String origSeverity = magnitude >= 6.0 ? "ORANGE" : (magnitude >= 5.0 ? "YELLOW" : "BLUE");
                String downgraded = downgrade(origSeverity);
                if (!downgraded.equals("INFO") && !downgraded.equals(origSeverity)) {
                    AlertEvent alert = buildAlert(event, downgraded, severityToLevel(downgraded),
                            "余震预警", "余震：" + buildEarthquakeTitle(event),
                            "主震" + ms.magnitude + "级后余震，距主震约" + String.format("%.0f", distanceKm) + "km",
                            "密切关注余震序列");
                    out.collect(alert);
                    return;
                }
            }
        }

        // 常规地震（YELLOW/BLUE），仅输出事件不产生告警
        if (magnitude >= 5.0 && (depth == null || depth > 70.0)) {
            AlertEvent alert = buildAlert(event, "YELLOW", 3, "有感地震",
                    buildEarthquakeTitle(event), buildEarthquakeMessage(event, false),
                    "关注后续情况");
            out.collect(alert);
        }
    }

    private AlertEvent buildAlert(DisasterEvent event, String severity, int level,
                                   String alertType, String title, String message, String suggestion) {
        AlertEvent alert = new AlertEvent();
        alert.setAlertId(UUID.randomUUID().toString());
        alert.setEventId(event.getEventId());
        alert.setDisasterCategory("EARTHQUAKE");
        alert.setAlertType(alertType);
        alert.setSeverity(severity);
        alert.setLevel(level);
        alert.setTitle(title);
        alert.setMessage(message);
        alert.setSuggestion(suggestion);
        alert.setLocation(event.getLocation());
        alert.setOccurrenceTime(event.getOccurrenceTime());
        alert.setAlertTime(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))
                .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        alert.setStatus("ACTIVE");
        alert.setTsunamiRisk(checkTsunamiRisk(event));

        if (event.getPrediction() != null) {
            alert.setPopulationAtRisk(event.getPrediction().getPopulationAtRisk());
        }
        return alert;
    }

    private String buildEarthquakeTitle(DisasterEvent event) {
        Double mag = event.getMetrics() != null ? event.getMetrics().getMagnitude() : 0.0;
        String loc = event.getLocation() != null && event.getLocation().getName() != null
                ? event.getLocation().getName() : "未知区域";
        return String.format("%s发生%.1f级地震", loc, mag);
    }

    private String buildEarthquakeMessage(DisasterEvent event, boolean isRed) {
        Double mag = event.getMetrics() != null ? event.getMetrics().getMagnitude() : 0.0;
        Double depth = event.getMetrics() != null ? event.getMetrics().getDepth() : 0.0;
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("震源深度%.0f公里", depth));
        if (isRed) {
            sb.append("，预估影响严重");
        }
        return sb.toString();
    }

    /** 检查海啸风险：mag >= 6.5, depth <= 30km, 沿海/海域 */
    private boolean checkTsunamiRisk(DisasterEvent event) {
        if (event.getMetrics() == null) return false;
        Double mag = event.getMetrics().getMagnitude();
        Double depth = event.getMetrics().getDepth();
        if (mag == null || depth == null) return false;
        if (mag < 6.5 || depth > 30.0) return false;

        String name = event.getLocation() != null ? event.getLocation().getName() : "";
        if (name != null) {
            for (String keyword : COASTAL_REGIONS) {
                if (name.contains(keyword)) return true;
            }
        }
        return false;
    }

    private String downgrade(String severity) {
        switch (severity) {
            case "RED": return "ORANGE";
            case "ORANGE": return "YELLOW";
            case "YELLOW": return "BLUE";
            default: return "INFO";
        }
    }

    private int severityToLevel(String severity) {
        switch (severity) {
            case "RED": return 1;
            case "ORANGE": return 2;
            case "YELLOW": return 3;
            case "BLUE": return 4;
            default: return 5;
        }
    }

    /** 计算两条地震时间差（小时） */
    private long computeTimeDiffHours(String time1, String time2) {
        try {
            ZonedDateTime t1 = ZonedDateTime.parse(time1);
            ZonedDateTime t2 = ZonedDateTime.parse(time2);
            return Math.abs(Duration.between(t1, t2).toHours());
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    /** Haversine 公式计算两点距离（km） */
    private double computeDistance(double lat1, double lng1, double lat2, double lng2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    // ---- 状态 POJO ----
    public static class MainShockState {
        public String eventId;
        public Double magnitude;
        public Double depth;
        public Double latitude;
        public Double longitude;
        public String occurrenceTime;
    }
}
