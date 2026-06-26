package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 灾害数据服务 — 直接调用 USGS / 和风天气 / 百度地图 API 获取实时数据
 * 不依赖 Kafka / Flink / HBase
 */
@Slf4j
@Service
public class DisasterDataService {

    @Value("${qweather.key}")
    private String qweatherKey;

    @Value("${qweather.host:api.qweather.com}")
    private String qweatherHost;

    @Value("${baidu.ak}")
    private String baiduAk;

    private final RestTemplate restTemplate;

    public DisasterDataService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    // ==================== 地震 ====================

    /**
     * 从 USGS FDSN Event API 获取最近24小时地震
     */
    public List<Map<String, Object>> fetchEarthquakes(Double minMagnitude) {
        double minMag = minMagnitude != null ? minMagnitude : 4.0;
        try {
            String usgsUrl = "https://earthquake.usgs.gov/fdsnws/event/1/query"
                    + "?format=geojson&minmagnitude=" + minMag + "&orderby=time";
            JSONObject root = httpGetJson(usgsUrl);
            if (root == null)
                return Collections.emptyList();

            JSONArray features = root.getJSONArray("features");
            if (features == null || features.isEmpty())
                return Collections.emptyList();

            List<Map<String, Object>> list = new ArrayList<>();
            for (int i = 0; i < features.size(); i++) {
                JSONObject feat = features.getJSONObject(i);
                JSONObject props = feat.getJSONObject("properties");
                JSONObject geom = feat.getJSONObject("geometry");
                if (props == null)
                    continue;

                JSONArray coords = geom != null ? geom.getJSONArray("coordinates") : null;

                Map<String, Object> eq = new LinkedHashMap<>();
                eq.put("eventId", feat.getString("id"));
                eq.put("source", "usgs");
                eq.put("disasterCategory", "EARTHQUAKE");
                eq.put("disasterName", "地震");

                double mag = props.getDoubleValue("mag");
                String severity = mag >= 7.0 ? "RED" : mag >= 6.0 ? "ORANGE" : mag >= 5.0 ? "YELLOW" : "BLUE";
                eq.put("severity", severity);
                eq.put("level", mag >= 7.0 ? 1 : mag >= 6.0 ? 2 : mag >= 5.0 ? 3 : 4);

                // location
                Map<String, Object> loc = new LinkedHashMap<>();
                loc.put("name", props.getString("place"));
                if (coords != null && coords.size() >= 2) {
                    loc.put("longitude", coords.getDouble(0));
                    loc.put("latitude", coords.getDouble(1));
                }
                eq.put("location", loc);

                // time
                long epochMs = props.getLongValue("time");
                if (epochMs > 0) {
                    eq.put("occurrenceTime", Instant.ofEpochMilli(epochMs)
                            .atZone(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
                }

                // metrics
                Map<String, Object> metrics = new LinkedHashMap<>();
                metrics.put("magnitude", mag);
                if (coords != null && coords.size() >= 3) {
                    metrics.put("depth", coords.getDouble(2));
                }
                metrics.put("cdi", props.get("cdi"));
                metrics.put("mmi", props.get("mmi"));
                metrics.put("sig", props.get("sig"));
                metrics.put("tsunami", props.get("tsunami"));
                eq.put("metrics", metrics);

                list.add(eq);
            }
            log.info("[USGS] 获取 {} 条地震数据", list.size());
            return list;
        } catch (Exception e) {
            log.error("[USGS] 地震数据获取失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 气象预警 ====================

    /** 监控城市 ID */
    private static final String[] MONITOR_CITIES = {
            "101010100", // 北京
            "101020100", // 上海
            "101270101", // 成都
            "101290101", // 昆明
            "101230101", // 福州
            "101280101", // 广州
            "101140101", // 拉萨
            "101130101", // 乌鲁木齐
            "101160101", // 兰州
            "101180101", // 郑州
    };

    private static final Map<String, String> TYPE_TO_CATEGORY = new HashMap<>();
    static {
        TYPE_TO_CATEGORY.put("11B01", "TYPHOON");
        TYPE_TO_CATEGORY.put("11B02", "RAINSTORM");
        TYPE_TO_CATEGORY.put("11B03", "SNOWSTORM");
        TYPE_TO_CATEGORY.put("11B04", "COLDWAVE");
        TYPE_TO_CATEGORY.put("11B05", "GALE");
        TYPE_TO_CATEGORY.put("11B06", "SANDSTORM");
        TYPE_TO_CATEGORY.put("11B07", "HEATWAVE");
        TYPE_TO_CATEGORY.put("11B08", "DROUGHT");
        TYPE_TO_CATEGORY.put("11B09", "THUNDERSTORM");
        TYPE_TO_CATEGORY.put("11B10", "HAIL");
        TYPE_TO_CATEGORY.put("11B11", "FROST");
        TYPE_TO_CATEGORY.put("11B12", "FOG");
        TYPE_TO_CATEGORY.put("11B13", "HAZE");
        TYPE_TO_CATEGORY.put("11B14", "ROAD_ICE");
        TYPE_TO_CATEGORY.put("11B16", "GALE");
        TYPE_TO_CATEGORY.put("11B19", "FOREST_FIRE");
        TYPE_TO_CATEGORY.put("11B20", "LANDSLIDE");
        TYPE_TO_CATEGORY.put("11B21", "COLDWAVE");
        TYPE_TO_CATEGORY.put("11B25", "TORNADO");
        TYPE_TO_CATEGORY.put("11B26", "STORM_SURGE");
    }

    private static final List<String> CHINA_CITIES = Arrays.asList(
            "101010100", "101020100", "101270101", "101290101",
            "101230101", "101280101", "101140101", "101130101",
            "101160101", "101180101");

    /**
     * 从和风天气获取实时气象预警
     */
    public List<Map<String, Object>> fetchWarnings(String filterType, String filterSeverity) {
        List<Map<String, Object>> all = new ArrayList<>();
        for (String cityId : MONITOR_CITIES) {
            try {
                String url = "https://" + qweatherHost + "/v7/warning/now?location=" + cityId
                        + "&key=" + qweatherKey;
                JSONObject root = httpGetJson(url);
                if (root == null || !"200".equals(root.getString("code")))
                    continue;

                JSONArray warnings = root.getJSONArray("warning");
                if (warnings == null)
                    continue;

                for (int i = 0; i < warnings.size(); i++) {
                    JSONObject w = warnings.getJSONObject(i);
                    String typeCode = w.getString("type");
                    String category = TYPE_TO_CATEGORY.getOrDefault(typeCode, "OTHER");
                    String sev = mapQWeatherLevel(w.getString("level"));

                    if (filterType != null && !filterType.equals(category))
                        continue;
                    if (filterSeverity != null && !filterSeverity.equals(sev))
                        continue;

                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("eventId", w.getString("id"));
                    item.put("source", "qweather");
                    item.put("disasterCategory", category);
                    item.put("disasterName", w.getString("typeName"));
                    item.put("severity", sev);
                    item.put("level", severityToLevel(sev));
                    item.put("alertType", w.getString("typeName"));
                    item.put("title", w.getString("title"));
                    item.put("message", w.getString("text"));
                    item.put("occurrenceTime", w.getString("pubTime"));
                    item.put("alertTime", w.getString("pubTime"));
                    item.put("status", "active".equals(w.getString("status")) ? "ACTIVE" : "CANCEL");
                    item.put("suggestion", w.getString("instruction"));

                    // validTime
                    Map<String, Object> vt = new LinkedHashMap<>();
                    vt.put("start", w.getString("startTime"));
                    vt.put("end", w.getString("endTime"));
                    item.put("validTime", vt);

                    all.add(item);
                }
            } catch (Exception e) {
                log.debug("[QWeather] 城市 {} 预警查询失败", cityId);
            }
        }
        log.info("[QWeather] 获取 {} 条预警", all.size());
        return all;
    }

    // ==================== 台风 ====================

    /**
     * 从和风天气获取活跃台风列表
     */
    public List<Map<String, Object>> fetchActiveTyphoons() {
        List<Map<String, Object>> list = new ArrayList<>();
        try {
            int year = Year.now().getValue();
            String url = "https://" + qweatherHost + "/v7/tropical/storm-list?year=" + year
                    + "&basin=NP&key=" + qweatherKey;
            JSONObject root = httpGetJson(url);
            if (root == null || !"200".equals(root.getString("code")))
                return list;

            JSONArray storms = root.getJSONArray("storm");
            if (storms == null)
                return list;

            for (int i = 0; i < storms.size(); i++) {
                JSONObject storm = storms.getJSONObject(i);
                String stormId = storm.getString("id");

                // 获取台风实时数据
                Map<String, Object> ty = new LinkedHashMap<>();
                ty.put("eventId", stormId);
                ty.put("source", "qweather");
                ty.put("disasterCategory", "TYPHOON");
                ty.put("disasterName", storm.getString("name"));

                try {
                    String detailUrl = "https://" + qweatherHost + "/v7/tropical/storm-track?stormid=" + stormId
                            + "&key=" + qweatherKey;
                    JSONObject detail = httpGetJson(detailUrl);
                    if (detail != null && detail.getJSONObject("now") != null) {
                        JSONObject now = detail.getJSONObject("now");
                        Map<String, Object> loc = new LinkedHashMap<>();
                        loc.put("name", storm.getString("name"));
                        loc.put("longitude", now.getDouble("lon"));
                        loc.put("latitude", now.getDouble("lat"));
                        ty.put("location", loc);

                        Map<String, Object> metrics = new LinkedHashMap<>();
                        metrics.put("windSpeed", now.getDouble("wind_speed") / 3.6); // km/h → m/s
                        metrics.put("magnitude", now.getDouble("pressure"));
                        metrics.put("moveDirection", now.getString("move_dir"));
                        metadataUtilForNow(now, metrics);
                        ty.put("metrics", metrics);

                        ty.put("occurrenceTime", detail.getString("updateTime"));

                        String typhoonLevel = now.getString("type"); // TD/TS/STS/TY/STY/SuperTY
                        String severity = "SuperTY".equals(typhoonLevel) || "STY".equals(typhoonLevel) ? "RED"
                                : "TY".equals(typhoonLevel) ? "ORANGE"
                                        : "STS".equals(typhoonLevel) ? "YELLOW" : "BLUE";
                        ty.put("severity", severity);
                        ty.put("level", severityToLevel(severity));
                    }
                } catch (Exception e) {
                    log.debug("[Typhoon] 台风 {} 详情获取失败", stormId);
                }

                if (!ty.containsKey("location")) {
                    // 只有基础信息没有坐标 → 跳过（可能已消散）
                    continue;
                }
                list.add(ty);
            }
            log.info("[Typhoon] 获取 {} 个活跃台风", list.size());
        } catch (Exception e) {
            log.error("[Typhoon] 获取失败: {}", e.getMessage());
        }
        return list;
    }

    private void metadataUtilForNow(JSONObject now, Map<String, Object> metrics) {
        if (now.containsKey("move_speed")) {
            metrics.put("moveSpeed", now.getDouble("move_speed"));
        }
    }

    /**
     * 获取台风路径（含预报）
     */
    public List<Map<String, Object>> fetchTyphoonTrack(String typhoonId, boolean includeForecast) {
        List<Map<String, Object>> track = new ArrayList<>();
        try {
            String url = "https://" + qweatherHost + "/v7/tropical/storm-track?stormid=" + typhoonId
                    + "&key=" + qweatherKey;
            JSONObject root = httpGetJson(url);
            if (root == null)
                return track;

            // 实况路径
            JSONArray trackArr = root.getJSONArray("track");
            if (trackArr != null) {
                for (int i = 0; i < trackArr.size(); i++) {
                    JSONObject p = trackArr.getJSONObject(i);
                    Map<String, Object> pt = new LinkedHashMap<>();
                    pt.put("time", p.getString("time"));
                    pt.put("longitude", p.getDouble("lon"));
                    pt.put("latitude", p.getDouble("lat"));
                    pt.put("windSpeed", p.getDouble("wind_speed") / 3.6);
                    pt.put("pressure", p.getDouble("pressure"));
                    pt.put("isForecast", false);
                    track.add(pt);
                }
            }

            // 预报路径
            if (includeForecast) {
                JSONArray fcArr = root.getJSONArray("forecast");
                if (fcArr != null) {
                    for (int i = 0; i < fcArr.size(); i++) {
                        JSONObject p = fcArr.getJSONObject(i);
                        Map<String, Object> pt = new LinkedHashMap<>();
                        pt.put("time", p.getString("fxTime"));
                        pt.put("longitude", p.getDouble("lon"));
                        pt.put("latitude", p.getDouble("lat"));
                        pt.put("isForecast", true);
                        track.add(pt);
                    }
                }
            }
        } catch (Exception e) {
            log.error("[Typhoon] 路径获取失败: {}", e.getMessage());
        }
        return track;
    }

    // ==================== 百度地图地理编码 ====================

    /**
     * 正向地理编码：关键词搜索
     */
    public Map<String, Object> searchLocation(String keyword) {
        try {
            // 判断是否为坐标格式（lat,lng）
            if (keyword != null && keyword.matches("^-?\\d+\\.\\d+,-?\\d+\\.\\d+$")) {
                return reverseGeocode(keyword);
            }
            String urlStr = "https://api.map.baidu.com/geocoding/v3/?address="
                    + URLEncoder.encode(keyword, "UTF-8") + "&output=json&ak=" + baiduAk;
            JSONObject response = httpGetJson(urlStr);
            if (response == null || response.getInteger("status") != 0)
                return null;

            JSONObject result = response.getJSONObject("result");
            if (result == null)
                return null;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", keyword);
            JSONObject loc = result.getJSONObject("location");
            if (loc != null) {
                item.put("lng", loc.getDouble("lng"));
                item.put("lat", loc.getDouble("lat"));
            }
            return item;
        } catch (Exception e) {
            log.error("百度地理编码失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 逆地理编码：经纬度转地址
     */
    public Map<String, Object> reverseGeocode(String location) {
        try {
            String[] parts = location.split(",");
            if (parts.length < 2)
                return null;
            String lat = parts[0].trim();
            String lng = parts[1].trim();
            String urlStr = "https://api.map.baidu.com/reverse_geocoding/v3/?location="
                    + lat + "," + lng + "&output=json&ak=" + baiduAk;
            JSONObject response = httpGetJson(urlStr);
            if (response == null || response.getInteger("status") != 0)
                return null;

            JSONObject result = response.getJSONObject("result");
            if (result == null)
                return null;

            Map<String, Object> item = new LinkedHashMap<>();
            // 提取城市名
            String cityName = result.getString("formatted_address");
            JSONObject addressDetail = result.getJSONObject("addressComponent");
            if (addressDetail != null) {
                String city = addressDetail.getString("city");
                String district = addressDetail.getString("district");
                if (city != null && !city.isEmpty()) {
                    cityName = city;
                    if (district != null && !district.isEmpty()) {
                        cityName = city + district;
                    }
                }
            }
            item.put("name", cityName);
            item.put("address", result.getString("formatted_address"));
            JSONObject loc = result.getJSONObject("location");
            if (loc != null) {
                item.put("lng", loc.getDouble("lng"));
                item.put("lat", loc.getDouble("lat"));
            }
            return item;
        } catch (Exception e) {
            log.error("百度逆地理编码失败: {}", e.getMessage());
            return null;
        }
    }

    // ==================== 工具方法 ====================

    private JSONObject httpGetJson(String urlStr) {
        try {
            String raw = restTemplate.getForObject(urlStr, String.class);
            if (raw == null)
                return null;
            return JSON.parseObject(raw);
        } catch (Exception e) {
            return null;
        }
    }

    private String mapQWeatherLevel(String level) {
        if (level == null)
            return "BLUE";
        switch (level) {
            case "红色":
                return "RED";
            case "橙色":
                return "ORANGE";
            case "黄色":
                return "YELLOW";
            case "蓝色":
                return "BLUE";
            default:
                return "INFO";
        }
    }

    private int severityToLevel(String severity) {
        if (severity == null)
            return 4;
        switch (severity) {
            case "RED":
                return 1;
            case "ORANGE":
                return 2;
            case "YELLOW":
                return 3;
            default:
                return 4;
        }
    }
}
