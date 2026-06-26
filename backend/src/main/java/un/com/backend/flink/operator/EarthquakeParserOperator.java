package un.com.backend.flink.operator;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import org.apache.flink.api.common.functions.FlatMapFunction;
import org.apache.flink.util.Collector;
import un.com.backend.flink.model.DisasterEvent;
import un.com.backend.flink.model.Location;
import un.com.backend.flink.model.Metrics;
import un.com.backend.flink.model.ValidTime;

import java.util.UUID;

/**
 * USGS 地震数据标准化算子
 * 将 USGS GeoJSON 格式转换为统一 DisasterEvent 模型
 *
 * 分级规则（开发计划 2.2.1）：
 * - 震级 >= 7.0 → severity=RED, level=1
 * - 6.0 <= 震级 < 7.0 且深度 <= 70km → ORANGE
 * - 5.0 <= 震级 < 6.0 → YELLOW
 * - 4.0 <= 震级 < 5.0 → BLUE
 * - 震级 < 4.0 → INFO
 */
public class EarthquakeParserOperator implements FlatMapFunction<String, DisasterEvent> {
    private static final long serialVersionUID = 1L;

    @Override
    public void flatMap(String rawJson, Collector<DisasterEvent> out) {
        try {
            JSONObject root = JSON.parseObject(rawJson);
            JSONArray features = root.getJSONArray("features");
            if (features == null || features.isEmpty()) return;

            for (int i = 0; i < features.size(); i++) {
                JSONObject feature = features.getJSONObject(i);
                JSONObject props = feature.getJSONObject("properties");
                if (props == null) continue;

                // 提取震级
                Double magnitude = props.getDouble("mag");
                if (magnitude == null || magnitude < 4.0) continue;

                // 提取深度
                JSONObject geometry = feature.getJSONObject("geometry");
                if (geometry == null) continue;
                JSONArray coords = geometry.getJSONArray("coordinates");
                if (coords == null || coords.size() < 3) continue;

                Double longitude = coords.getDouble(0);
                Double latitude = coords.getDouble(1);
                Double depth = coords.getDouble(2);

                // 构造位置信息
                Location location = new Location();
                location.setLongitude(longitude);
                location.setLatitude(latitude);
                // 尝试从 USGS place 字段解析地名
                String place = props.getString("place");
                location.setName(place != null ? place : "未知区域");

                // 按震级和深度分级
                String severity;
                int level;
                if (magnitude >= 7.0) {
                    severity = "RED";
                    level = 1;
                } else if (magnitude >= 6.0 && depth <= 70.0) {
                    severity = "ORANGE";
                    level = 2;
                } else if (magnitude >= 5.0) {
                    severity = "YELLOW";
                    level = 3;
                } else {
                    severity = "BLUE";
                    level = 4;
                }

                // 构造指标
                Metrics metrics = new Metrics();
                metrics.setMagnitude(magnitude);
                metrics.setDepth(depth);

                // 构造 DisasterEvent
                DisasterEvent event = new DisasterEvent();
                event.setEventId("usgs_" + props.getString("code"));
                event.setSource("usgs");
                event.setDisasterCategory("EARTHQUAKE");
                event.setDisasterName("地震");
                event.setSeverity(severity);
                event.setLevel(level);
                event.setLocation(location);
                event.setOccurrenceTime(parseTime(props.getLong("time")));
                event.setMetrics(metrics);
                event.setRawData(feature);

                out.collect(event);
            }
        } catch (Exception e) {
            System.err.println("[EarthquakeParser] 解析失败: " + e.getMessage());
        }
    }

    private String parseTime(Long epochMillis) {
        if (epochMillis == null) return null;
        try {
            java.time.Instant instant = java.time.Instant.ofEpochMilli(epochMillis);
            return java.time.ZonedDateTime.ofInstant(instant, java.time.ZoneId.of("Asia/Shanghai"))
                    .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        } catch (Exception e) {
            return null;
        }
    }
}
