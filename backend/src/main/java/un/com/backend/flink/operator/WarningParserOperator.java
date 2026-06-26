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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 和风天气预警数据标准化算子
 * 将和风预警 JSON 转换为统一 DisasterEvent 模型
 *
 * 包含 typeCode → disasterCategory 映射（附录完整映射表）
 * level 映射：红/橙/黄/蓝 → RED/ORANGE/YELLOW/BLUE
 */
public class WarningParserOperator implements FlatMapFunction<String, DisasterEvent> {
    private static final long serialVersionUID = 1L;

    /** 和风 typeCode → disasterCategory 映射表 */
    private static final Map<String, String> TYPE_CODE_MAP = new HashMap<>();
    static {
        TYPE_CODE_MAP.put("11B01", "TYPHOON");       // 台风
        TYPE_CODE_MAP.put("11B02", "RAINSTORM");      // 暴雨
        TYPE_CODE_MAP.put("11B03", "SNOWSTORM");      // 暴雪
        TYPE_CODE_MAP.put("11B04", "COLDWAVE");       // 寒潮
        TYPE_CODE_MAP.put("11B05", "GALE");           // 大风
        TYPE_CODE_MAP.put("11B06", "SANDSTORM");      // 沙尘暴
        TYPE_CODE_MAP.put("11B07", "HEATWAVE");       // 高温
        TYPE_CODE_MAP.put("11B08", "DROUGHT");        // 干旱
        TYPE_CODE_MAP.put("11B09", "THUNDERSTORM");   // 雷电
        TYPE_CODE_MAP.put("11B10", "HAIL");           // 冰雹
        TYPE_CODE_MAP.put("11B11", "FROST");          // 霜冻
        TYPE_CODE_MAP.put("11B12", "FOG");            // 大雾
        TYPE_CODE_MAP.put("11B13", "HAZE");           // 霾
        TYPE_CODE_MAP.put("11B14", "ROAD_ICE");       // 道路结冰
        TYPE_CODE_MAP.put("11B16", "GALE");           // 雷雨大风 → GALE
        TYPE_CODE_MAP.put("11B19", "FOREST_FIRE");    // 森林火险
        TYPE_CODE_MAP.put("11B20", "LANDSLIDE");      // 地质灾害
        TYPE_CODE_MAP.put("11B21", "COLDWAVE");       // 低温 → COLDWAVE
        TYPE_CODE_MAP.put("11B25", "TORNADO");        // 龙卷风
        TYPE_CODE_MAP.put("11B26", "STORM_SURGE");    // 风暴潮
    }

    /** 灾害中文名称映射 */
    private static final Map<String, String> DISASTER_NAME_MAP = new HashMap<>();
    static {
        DISASTER_NAME_MAP.put("TYPHOON", "台风");
        DISASTER_NAME_MAP.put("RAINSTORM", "暴雨");
        DISASTER_NAME_MAP.put("SNOWSTORM", "暴雪");
        DISASTER_NAME_MAP.put("COLDWAVE", "寒潮");
        DISASTER_NAME_MAP.put("GALE", "大风");
        DISASTER_NAME_MAP.put("SANDSTORM", "沙尘暴");
        DISASTER_NAME_MAP.put("HEATWAVE", "高温");
        DISASTER_NAME_MAP.put("DROUGHT", "干旱");
        DISASTER_NAME_MAP.put("THUNDERSTORM", "雷电");
        DISASTER_NAME_MAP.put("HAIL", "冰雹");
        DISASTER_NAME_MAP.put("FROST", "霜冻");
        DISASTER_NAME_MAP.put("FOG", "大雾");
        DISASTER_NAME_MAP.put("HAZE", "霾");
        DISASTER_NAME_MAP.put("ROAD_ICE", "道路结冰");
        DISASTER_NAME_MAP.put("FOREST_FIRE", "森林火险");
        DISASTER_NAME_MAP.put("LANDSLIDE", "地质灾害");
        DISASTER_NAME_MAP.put("TORNADO", "龙卷风");
        DISASTER_NAME_MAP.put("STORM_SURGE", "风暴潮");
    }

    /** 等级映射表 */
    private static final Map<String, String> LEVEL_MAP = new HashMap<>();
    static {
        LEVEL_MAP.put("红色", "RED");
        LEVEL_MAP.put("橙色", "ORANGE");
        LEVEL_MAP.put("黄色", "YELLOW");
        LEVEL_MAP.put("蓝色", "BLUE");
    }

    private static final Map<String, Integer> LEVEL_NUM_MAP = new HashMap<>();
    static {
        LEVEL_NUM_MAP.put("RED", 1);
        LEVEL_NUM_MAP.put("ORANGE", 2);
        LEVEL_NUM_MAP.put("YELLOW", 3);
        LEVEL_NUM_MAP.put("BLUE", 4);
    }

    @Override
    public void flatMap(String rawJson, Collector<DisasterEvent> out) {
        try {
            JSONObject root = JSON.parseObject(rawJson);
            JSONArray warnings = root.getJSONArray("warning");
            if (warnings == null || warnings.isEmpty()) return;

            for (int i = 0; i < warnings.size(); i++) {
                JSONObject w = warnings.getJSONObject(i);
                String typeCode = w.getString("type");
                String typeName = w.getString("typeName");
                String levelColor = w.getString("level");  // 红色/橙色/黄色/蓝色

                String severity = LEVEL_MAP.getOrDefault(levelColor, "INFO");
                int levelNum = LEVEL_NUM_MAP.getOrDefault(severity, 5);
                String category = TYPE_CODE_MAP.getOrDefault(typeCode, "RAINSTORM");
                String disasterName = DISASTER_NAME_MAP.getOrDefault(category, typeName);

                // 构造位置
                Location location = new Location();
                location.setName(w.getString("sender"));
                location.setCity(extractCity(w.getString("sender")));

                // 构造有效期
                ValidTime validTime = new ValidTime();
                validTime.setStart(w.getString("pubTime"));
                validTime.setEnd(w.getString("endTime"));

                // 构造指标（预警中的关键数值）
                Metrics metrics = new Metrics();
                String text = w.getString("text");
                if (text != null) {
                    metrics.setRainfall(extractRainfall(text));
                    metrics.setWindSpeed(extractWindSpeed(text));
                    metrics.setTemperature(extractTemperature(text));
                }

                DisasterEvent event = new DisasterEvent();
                event.setEventId("qw_warn_" + w.getString("id"));
                event.setSource("qweather");
                event.setDisasterCategory(category);
                event.setDisasterName(disasterName);
                event.setSeverity(severity);
                event.setLevel(levelNum);
                event.setLocation(location);
                event.setOccurrenceTime(w.getString("pubTime"));
                event.setValidTime(validTime);
                event.setMetrics(metrics);
                event.setRawData(w);

                out.collect(event);
            }
        } catch (Exception e) {
            System.err.println("[WarningParser] 解析失败: " + e.getMessage());
        }
    }

    private String extractCity(String sender) {
        if (sender == null) return null;
        // 常见格式："XX省XX市气象台" 或 "XX市气象台"
        int provIdx = sender.indexOf("省");
        int cityIdx = sender.indexOf("市");
        if (cityIdx > 0) {
            int start = provIdx > 0 ? provIdx + 1 : 0;
            return sender.substring(start, cityIdx + 1);
        }
        return sender;
    }

    private Double extractRainfall(String text) {
        try {
            java.util.regex.Pattern p = java.util.regex.Pattern.compile("(\\d+(\\.\\d+)?)\\s*毫米");
            java.util.regex.Matcher m = p.matcher(text);
            if (m.find()) return Double.parseDouble(m.group(1));
        } catch (Exception ignored) {}
        return null;
    }

    private Double extractWindSpeed(String text) {
        try {
            java.util.regex.Pattern p = java.util.regex.Pattern.compile("(\\d+(\\.\\d+)?)\\s*米/秒");
            java.util.regex.Matcher m = p.matcher(text);
            if (m.find()) return Double.parseDouble(m.group(1));
        } catch (Exception ignored) {}
        return null;
    }

    private Double extractTemperature(String text) {
        try {
            java.util.regex.Pattern p = java.util.regex.Pattern.compile("(\\d+(\\.\\d+)?)\\s*[℃度]");
            java.util.regex.Matcher m = p.matcher(text);
            if (m.find()) return Double.parseDouble(m.group(1));
        } catch (Exception ignored) {}
        return null;
    }
}
