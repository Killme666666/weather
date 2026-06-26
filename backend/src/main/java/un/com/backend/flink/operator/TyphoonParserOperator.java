package un.com.backend.flink.operator;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import org.apache.flink.api.common.functions.FlatMapFunction;
import org.apache.flink.util.Collector;
import un.com.backend.flink.model.DisasterEvent;
import un.com.backend.flink.model.Location;
import un.com.backend.flink.model.Metrics;

import java.util.UUID;

/**
 * 和风天气台风数据标准化算子
 * 将和风台风列表 JSON 转换为统一 DisasterEvent 模型
 *
 * 台风等级映射：
 * - 超强台风(SuperTY): >= 51.0 m/s → RED, level=1
 * - 强台风(STY): 41.5-50.9 → RED, level=1
 * - 台风(TY): 32.7-41.4 → ORANGE, level=2
 * - 强热带风暴(STS): 24.5-32.6 → YELLOW, level=3
 * - 热带风暴(TS): 17.2-24.4 → YELLOW, level=3
 * - 热带低压(TD): < 17.2 → INFO, level=5
 */
public class TyphoonParserOperator implements FlatMapFunction<String, DisasterEvent> {
    private static final long serialVersionUID = 1L;

    @Override
    public void flatMap(String rawJson, Collector<DisasterEvent> out) {
        try {
            JSONObject root = JSON.parseObject(rawJson);
            JSONArray stormList = root.getJSONArray("storm");
            if (stormList == null || stormList.isEmpty()) return;

            for (int i = 0; i < stormList.size(); i++) {
                JSONObject storm = stormList.getJSONObject(i);
                String typhoonId = storm.getString("id");

                // 获取当前台风基本信息
                String name = storm.getString("name_cn");
                if (name == null) name = storm.getString("name");

                JSONObject now = storm.getJSONObject("now");
                if (now == null) continue;

                // 当前位置
                Double lat = now.getDouble("lat");
                Double lng = now.getDouble("lng");
                Double windSpeed = now.getDouble("wind_speed");
                Double pressure = now.getDouble("pressure");
                String moveDir = now.getString("move_direction");
                Double moveSpeed = now.getDouble("move_speed");

                // 台风等级分类
                String severity;
                int level;
                String disasterName;
                if (windSpeed != null) {
                    if (windSpeed >= 51.0) {
                        severity = "RED"; level = 1; disasterName = "超强台风";
                    } else if (windSpeed >= 41.5) {
                        severity = "RED"; level = 1; disasterName = "强台风";
                    } else if (windSpeed >= 32.7) {
                        severity = "ORANGE"; level = 2; disasterName = "台风";
                    } else if (windSpeed >= 24.5) {
                        severity = "YELLOW"; level = 3; disasterName = "强热带风暴";
                    } else if (windSpeed >= 17.2) {
                        severity = "YELLOW"; level = 3; disasterName = "热带风暴";
                    } else {
                        severity = "INFO"; level = 5; disasterName = "热带低压";
                    }
                } else {
                    severity = "INFO"; level = 5; disasterName = "未知";
                }

                // 构造位置
                Location location = new Location();
                location.setName("台风" + name);
                location.setLongitude(lng);
                location.setLatitude(lat);

                // 构造指标
                Metrics metrics = new Metrics();
                metrics.setWindSpeed(windSpeed);
                if (pressure != null) metrics.setMagnitude(pressure.doubleValue()); // 复用存气压

                DisasterEvent event = new DisasterEvent();
                event.setEventId("typhoon_" + typhoonId);
                event.setSource("qweather");
                event.setDisasterCategory("TYPHOON");
                event.setDisasterName(disasterName);
                event.setSeverity(severity);
                event.setLevel(level);
                event.setLocation(location);
                event.setMetrics(metrics);
                event.setRawData(storm);

                out.collect(event);
            }
        } catch (Exception e) {
            System.err.println("[TyphoonParser] 解析失败: " + e.getMessage());
        }
    }
}
