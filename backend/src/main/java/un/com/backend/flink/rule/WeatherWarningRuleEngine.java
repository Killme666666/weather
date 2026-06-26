package un.com.backend.flink.rule;

import org.apache.flink.api.common.state.ValueState;
import org.apache.flink.api.common.state.ValueStateDescriptor;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.util.Collector;
import un.com.backend.flink.model.AlertEvent;
import un.com.backend.flink.model.DisasterEvent;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * 气象预警规则引擎 - 基于 Flink KeyedProcessFunction
 *
 * Key = locationId + warningType（确保同区域同类型去重）
 * 使用 Timer 处理预警过期
 *
 * 规则1 - 直接告警: severity == RED → 立即输出 RED
 * 规则2 - 等级升级:
 *   - 暴雨橙色 + 持续3小时 → 升级 RED
 *   - 高温橙色 + 持续3天 → 升级 RED
 *   - 森林火险橙色 + 大风黄色 → 升级 RED
 * 规则3 - 多灾种叠加:
 *   - 台风黄色 + 暴雨黄色 → 合并升级
 *   - 暴雨橙色 + 滑坡/泥石流橙色 → 升级 RED
 * 规则4 - 去重: 同区域同类型6小时内等级相同不重复输出
 */
public class WeatherWarningRuleEngine extends KeyedProcessFunction<String, DisasterEvent, AlertEvent> {
    private static final long serialVersionUID = 1L;

    /** 上一次输出的告警状态 */
    private ValueState<LastAlertState> lastAlertState;
    /** 当前区域正在生效的预警类型和时长累积 */
    private ValueState<ActiveWarningState> activeWarningState;

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        lastAlertState = getRuntimeContext().getState(
                new ValueStateDescriptor<>("last-alert-state", LastAlertState.class));
        activeWarningState = getRuntimeContext().getState(
                new ValueStateDescriptor<>("active-warning-state", ActiveWarningState.class));
    }

    @Override
    public void processElement(DisasterEvent event, Context ctx, Collector<AlertEvent> out) throws Exception {
        String category = event.getDisasterCategory();
        String severity = event.getSeverity();
        if (category == null || severity == null) return;
        if (category.equals("EARTHQUAKE") || category.equals("TYPHOON")) return; // 由专属引擎处理

        long currentTime = System.currentTimeMillis();
        String cityId = extractCityId(event);
        String key = cityId + "_" + category;

        // 注册定时器：预警过期时间
        if (event.getValidTime() != null && event.getValidTime().getEnd() != null) {
            try {
                ZonedDateTime endTime = ZonedDateTime.parse(event.getValidTime().getEnd());
                long endMillis = endTime.toInstant().toEpochMilli();
                ctx.timerService().registerProcessingTimeTimer(endMillis);
            } catch (Exception ignored) {}
        }

        LastAlertState last = lastAlertState.value();
        ActiveWarningState active = activeWarningState.value();

        String finalSeverity = severity;
        String alertType = event.getDisasterName() + severityToChinese(severity) + "预警";
        String suggestion = "";
        String message = buildWarningMessage(event);

        // 规则1：红色直接告警
        if ("RED".equals(severity)) {
            suggestion = "启动一级应急响应";
            AlertEvent alert = buildAlert(event, "RED", 1, alertType, message, suggestion);
            updateState(stateFor(event), currentTime);
            out.collect(alert);
            updateActiveState(event, key);
            return;
        }

        // 规则2：等级升级逻辑
        if (active != null && active.category != null) {
            long sinceMs = currentTime - active.sinceTimestamp;

            // 暴雨橙色持续3小时 → RED
            if ("RAINSTORM".equals(category) && "ORANGE".equals(severity)
                    && sinceMs >= 3 * 3600_000L) {
                alertType = "暴雨升级红色预警";
                message = "暴雨橙色预警已持续3小时以上，升级为红色预警！请注意防范山洪、内涝等次生灾害";
                suggestion = "启动一级应急响应";
                AlertEvent alert = buildAlert(event, "RED", 1, alertType, message, suggestion);
                updateState(stateFor(event), currentTime);
                out.collect(alert);
                updateActiveState(event, key);
                return;
            }

            // 高温橙色持续3天 → RED
            if ("HEATWAVE".equals(category) && "ORANGE".equals(severity)
                    && sinceMs >= 3 * 24 * 3600_000L) {
                alertType = "高温升级红色预警";
                message = "高温橙色预警已持续3天以上，升级为红色预警！请注意防暑降温";
                suggestion = "启动一级应急响应，发布高温停工通知";
                AlertEvent alert = buildAlert(event, "RED", 1, alertType, message, suggestion);
                updateState(stateFor(event), currentTime);
                out.collect(alert);
                updateActiveState(event, key);
                return;
            }
        }

        // 森林火险橙色 + 大风黄色 → RED
        if ("FOREST_FIRE".equals(category) && "ORANGE".equals(severity)
                && active != null && "GALE".equals(active.category) && "YELLOW".equals(active.severity)) {
            alertType = "森林火险升级红色预警";
            message = "橙色森林火险 + 黄色大风叠加，火险等级升级为红色预警！";
            suggestion = "启动一级应急响应，严禁野外用火";
            AlertEvent alert = buildAlert(event, "RED", 1, alertType, message, suggestion);
            updateState(stateFor(event), currentTime);
            out.collect(alert);
            updateActiveState(event, key);
            return;
        }

        // 规则3：多灾种叠加
        if (active != null && active.category != null
                && !active.category.equals(category)) {

            // 台风黄色 + 暴雨黄色 → 升级 ORANGE
            if (isDisasterOverlay(category, severity, active.category, active.severity,
                    "TYPHOON", "YELLOW", "RAINSTORM", "YELLOW")) {
                String mergedTitle = "台风+暴雨叠加预警";
                message = "黄色台风预警和黄色暴雨预警同时生效，影响升级！请注意防范风雨叠加影响";
                suggestion = "启动二级应急响应";
                AlertEvent alert = buildAlert(event, "ORANGE", 2, mergedTitle, message, suggestion);
                updateState(stateFor(event), currentTime);
                out.collect(alert);
                updateActiveState(event, key);
                return;
            }

            // 暴雨橙色 + 地质灾害橙色 → RED
            if (isDisasterOverlay(category, severity, active.category, active.severity,
                    "RAINSTORM", "ORANGE", "LANDSLIDE", "ORANGE")) {
                String mergedTitle = "暴雨+地质灾害叠加预警";
                message = "橙色暴雨和橙色地质灾害预警叠加，升级为红色预警！注意防范滑坡、泥石流";
                suggestion = "启动一级应急响应，组织受威胁区域群众转移";
                AlertEvent alert = buildAlert(event, "RED", 1, mergedTitle, message, suggestion);
                updateState(stateFor(event), currentTime);
                out.collect(alert);
                updateActiveState(event, key);
                return;
            }
        }

        // 规则4：去重 - 6小时内同等级不重复输出
        if (last != null && last.category != null && last.category.equals(category)
                && severity.equals(last.severity)
                && (currentTime - last.timestamp) < 6 * 3600_000L) {
            System.out.println("[WeatherWarning] 6小时内去重: " + key + " severity=" + severity);
            return;
        }

        // 正常告警
        int level = severityToLevel(severity);
        AlertEvent alert = buildAlert(event, severity, level, alertType, message, suggestion);
        updateState(stateFor(event), currentTime);
        out.collect(alert);
        updateActiveState(event, key);
    }

    /** 定时器回调：预警过期 */
    @Override
    public void onTimer(long timestamp, OnTimerContext ctx, Collector<AlertEvent> out) throws Exception {
        LastAlertState last = lastAlertState.value();
        if (last != null && last.eventId != null) {
            // 输出取消状态的告警
            AlertEvent cancel = new AlertEvent();
            cancel.setAlertId(UUID.randomUUID().toString());
            cancel.setEventId(last.eventId);
            cancel.setDisasterCategory(last.category);
            cancel.setAlertType("预警过期取消");
            cancel.setSeverity(last.severity);
            cancel.setLevel(severityToLevel(last.severity));
            cancel.setTitle("预警已过期");
            cancel.setMessage("该预警已超过有效期，自动取消");
            cancel.setStatus("CANCELLED");
            cancel.setAlertTime(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))
                    .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            out.collect(cancel);
        }
        lastAlertState.clear();
        activeWarningState.clear();
    }

    /** 判断两个灾害是否形成叠加 */
    private boolean isDisasterOverlay(String cat1, String sev1, String cat2, String sev2,
                                       String targetCat1, String targetSev1,
                                       String targetCat2, String targetSev2) {
        // 双向匹配
        boolean match1 = targetCat1.equals(cat1) && targetSev1.equals(sev1)
                && targetCat2.equals(cat2) && targetSev2.equals(sev2);
        boolean match2 = targetCat1.equals(cat2) && targetSev1.equals(sev2)
                && targetCat2.equals(cat1) && targetSev2.equals(sev1);
        return match1 || match2;
    }

    private AlertEvent buildAlert(DisasterEvent event, String severity, int level,
                                   String alertType, String message, String suggestion) {
        AlertEvent alert = new AlertEvent();
        alert.setAlertId(UUID.randomUUID().toString());
        alert.setEventId(event.getEventId());
        alert.setDisasterCategory(event.getDisasterCategory());
        alert.setAlertType(alertType);
        alert.setSeverity(severity);
        alert.setLevel(level);
        alert.setTitle(alertType);
        alert.setMessage(message);
        alert.setSuggestion(suggestion);
        alert.setLocation(event.getLocation());
        alert.setOccurrenceTime(event.getOccurrenceTime());
        alert.setAlertTime(java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))
                .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        alert.setStatus("ACTIVE");
        return alert;
    }

    private String buildWarningMessage(DisasterEvent event) {
        StringBuilder sb = new StringBuilder();
        if (event.getLocation() != null && event.getLocation().getCity() != null) {
            sb.append(event.getLocation().getCity());
        }
        sb.append(event.getDisasterName()).append(severityToChinese(event.getSeverity())).append("预警");
        if (event.getMetrics() != null) {
            if (event.getMetrics().getRainfall() != null) {
                sb.append("，降雨量").append(event.getMetrics().getRainfall()).append("mm");
            }
            if (event.getMetrics().getWindSpeed() != null) {
                sb.append("，风速").append(event.getMetrics().getWindSpeed()).append("m/s");
            }
            if (event.getMetrics().getTemperature() != null) {
                sb.append("，气温").append(event.getMetrics().getTemperature()).append("℃");
            }
        }
        return sb.toString();
    }

    private String extractCityId(DisasterEvent event) {
        if (event.getLocation() == null) return "unknown";
        String city = event.getLocation().getCity();
        if (city != null && !city.isEmpty()) return city;
        String name = event.getLocation().getName();
        return name != null ? name : "unknown";
    }

    private LastAlertState stateFor(DisasterEvent event) {
        LastAlertState s = new LastAlertState();
        s.eventId = event.getEventId();
        s.category = event.getDisasterCategory();
        s.severity = event.getSeverity();
        return s;
    }

    private void updateState(LastAlertState state, long timestamp) throws Exception {
        state.timestamp = timestamp;
        lastAlertState.update(state);
    }

    private void updateActiveState(DisasterEvent event, String key) throws Exception {
        ActiveWarningState state = new ActiveWarningState();
        state.category = event.getDisasterCategory();
        state.severity = event.getSeverity();
        state.sinceTimestamp = System.currentTimeMillis();
        activeWarningState.update(state);
    }

    private String severityToChinese(String severity) {
        switch (severity) {
            case "RED": return "红色";
            case "ORANGE": return "橙色";
            case "YELLOW": return "黄色";
            case "BLUE": return "蓝色";
            default: return "";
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

    // ---- 状态 POJO ----
    public static class LastAlertState {
        public String eventId;
        public String category;
        public String severity;
        public long timestamp;
    }

    public static class ActiveWarningState {
        public String category;
        public String severity;
        public long sinceTimestamp;
    }
}
