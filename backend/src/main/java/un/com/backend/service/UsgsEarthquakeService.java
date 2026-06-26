package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * USGS 地震全套 API 服务
 * 覆盖: FDSN Event Query/Count, GeoServe, NSHMP Hazard, Seismic Design
 */
@Slf4j
@Service
public class UsgsEarthquakeService {

    private static final String FDSN_BASE = "https://earthquake.usgs.gov/fdsnws/event/1";
    private static final String GEOSERVE_BASE = "https://earthquake.usgs.gov/ws/geoserve";
    private static final String NSHMP_BASE = "https://earthquake.usgs.gov/nshmp-haz-ws";
    private static final String DESIGN_BASE = "https://earthquake.usgs.gov/ws/seismic-design";

    private final RestTemplate restTemplate;

    public UsgsEarthquakeService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    // ==================== FDSN 地震查询 ====================

    /**
     * 地震事件查询 - 支持全套 FDSN 参数
     */
    public List<Map<String, Object>> queryEarthquakes(Map<String, Object> params) {
        StringBuilder url = new StringBuilder(FDSN_BASE + "/query?format=geojson");
        appendParam(url, "starttime", params.get("starttime"));
        appendParam(url, "endtime", params.get("endtime"));
        appendParam(url, "minmagnitude", params.get("minmagnitude"));
        appendParam(url, "maxmagnitude", params.get("maxmagnitude"));
        appendParam(url, "mindepth", params.get("mindepth"));
        appendParam(url, "maxdepth", params.get("maxdepth"));
        appendParam(url, "minlatitude", params.get("minlatitude"));
        appendParam(url, "maxlatitude", params.get("maxlatitude"));
        appendParam(url, "minlongitude", params.get("minlongitude"));
        appendParam(url, "maxlongitude", params.get("maxlongitude"));
        appendParam(url, "latitude", params.get("latitude"));
        appendParam(url, "longitude", params.get("longitude"));
        appendParam(url, "maxradiuskm", params.get("maxradiuskm"));
        appendParam(url, "eventid", params.get("eventid"));
        appendParam(url, "limit", params.get("limit"));
        appendParam(url, "offset", params.get("offset"));
        appendParam(url, "orderby", params.get("orderby"));
        appendParam(url, "eventtype", params.get("eventtype"));
        appendParam(url, "alertlevel", params.get("alertlevel"));
        appendParam(url, "reviewstatus", params.get("reviewstatus"));
        appendParam(url, "includeallmagnitudes", params.get("includeallmagnitudes"));
        appendParam(url, "includeallorigins", params.get("includeallorigins"));
        appendParam(url, "catalog", params.get("catalog"));
        appendParam(url, "contributor", params.get("contributor"));
        appendParam(url, "producttype", params.get("producttype"));

        try {
            JSONObject root = httpGetJson(url.toString());
            if (root == null) return Collections.emptyList();

            JSONArray features = root.getJSONArray("features");
            if (features == null || features.isEmpty()) return Collections.emptyList();

            List<Map<String, Object>> list = new ArrayList<>();
            for (int i = 0; i < features.size(); i++) {
                list.add(parseUsgsFeature(features.getJSONObject(i)));
            }
            log.info("[USGS] FDSN 查询返回 {} 条地震", list.size());
            return list;
        } catch (Exception e) {
            log.error("[USGS] FDSN 查询失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /** 地震事件统计 */
    public long countEarthquakes(Map<String, Object> params) {
        StringBuilder url = new StringBuilder(FDSN_BASE + "/count?format=geojson");
        appendParam(url, "starttime", params.get("starttime"));
        appendParam(url, "endtime", params.get("endtime"));
        appendParam(url, "minmagnitude", params.get("minmagnitude"));
        appendParam(url, "maxmagnitude", params.get("maxmagnitude"));
        appendParam(url, "minlatitude", params.get("minlatitude"));
        appendParam(url, "maxlatitude", params.get("maxlatitude"));
        appendParam(url, "minlongitude", params.get("minlongitude"));
        appendParam(url, "maxlongitude", params.get("maxlongitude"));
        appendParam(url, "latitude", params.get("latitude"));
        appendParam(url, "longitude", params.get("longitude"));
        appendParam(url, "maxradiuskm", params.get("maxradiuskm"));
        appendParam(url, "eventtype", params.get("eventtype"));

        try {
            JSONObject root = httpGetJson(url.toString());
            if (root == null) return 0;
            return root.getLongValue("count");
        } catch (Exception e) {
            log.error("[USGS] count 查询失败: {}", e.getMessage());
            return 0;
        }
    }

    /** 获取可用目录列表 */
    public List<String> getCatalogs() {
        try {
            String raw = restTemplate.getForObject(FDSN_BASE + "/catalogs", String.class);
            if (raw == null) return Collections.emptyList();
            return Arrays.asList(raw.replace("\"", "").split("[,\\n\\r]+"));
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** 获取可用贡献者列表 */
    public List<String> getContributors() {
        try {
            String raw = restTemplate.getForObject(FDSN_BASE + "/contributors", String.class);
            if (raw == null) return Collections.emptyList();
            return Arrays.asList(raw.replace("\"", "").split("[,\\n\\r]+"));
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** FDSN 服务版本号 */
    public String getVersion() {
        try {
            return restTemplate.getForObject(FDSN_BASE + "/version", String.class);
        } catch (Exception e) {
            return "unknown";
        }
    }

    // ==================== GeoServe ====================

    /** GeoServe Places - 根据坐标查找附近地名 */
    public List<Map<String, Object>> geoservePlaces(double lat, double lng, Integer maxRadiusKm, Integer limit, String type) {
        StringBuilder url = new StringBuilder(GEOSERVE_BASE + "/places.json");
        url.append("?latitude=").append(lat).append("&longitude=").append(lng);
        url.append("&maxradiuskm=").append(maxRadiusKm != null ? maxRadiusKm : 100);
        url.append("&limit=").append(limit != null ? limit : 5);
        if (type != null) url.append("&type=").append(type);

        try {
            JSONArray arr = httpGetArray(url.toString());
            List<Map<String, Object>> list = new ArrayList<>();
            if (arr != null) {
                for (int i = 0; i < arr.size(); i++) {
                    list.add(arr.getJSONObject(i));
                }
            }
            return list;
        } catch (Exception e) {
            log.error("[GeoServe] places 查询失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /** GeoServe Regions - 根据坐标获取区域信息 */
    public Map<String, Object> geoserveRegions(double lat, double lng, String type, boolean includeGeometry) {
        StringBuilder url = new StringBuilder(GEOSERVE_BASE + "/regions.json");
        url.append("?latitude=").append(lat).append("&longitude=").append(lng);
        url.append("&type=").append(type != null ? type : "fe");
        url.append("&includeGeometry=").append(includeGeometry);

        try {
            return httpGetJson(url.toString());
        } catch (Exception e) {
            log.error("[GeoServe] regions 查询失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /** GeoServe Layers - 获取图层数据 */
    public Map<String, Object> geoserveLayers(String type) {
        try {
            return httpGetJson(GEOSERVE_BASE + "/layers.json?type=" + (type != null ? type : "fe"));
        } catch (Exception e) {
            log.error("[GeoServe] layers 查询失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    // ==================== NSHMP 地震危害 ====================

    /** NSHMP Hazard - 概率性地震危害曲线 */
    public Map<String, Object> nshmpHazard(String edition, String region, double lng, double lat,
                                            String imt, int vs30) {
        String url = String.format("%s/hazard?edition=%s&region=%s&longitude=%f&latitude=%f&imt=%s&vs30=%d",
                NSHMP_BASE, edition, region, lng, lat, imt, vs30);
        try {
            return httpGetJson(url);
        } catch (Exception e) {
            log.error("[NSHMP] hazard 查询失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /** NSHMP Deagg - 危害解聚 */
    public Map<String, Object> nshmpDeagg(String edition, String region, double lng, double lat,
                                           String imt, int vs30, int returnPeriod) {
        String url = String.format("%s/deagg?edition=%s&region=%s&longitude=%f&latitude=%f&imt=%s&vs30=%d&returnperiod=%d",
                NSHMP_BASE, edition, region, lng, lat, imt, vs30, returnPeriod);
        try {
            return httpGetJson(url);
        } catch (Exception e) {
            log.error("[NSHMP] deagg 查询失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /** NSHMP Rate - 年发生频率 */
    public Map<String, Object> nshmpRate(String edition, String region, double lng, double lat, double distance) {
        String url = String.format("%s/rate?edition=%s&region=%s&longitude=%f&latitude=%f&distance=%f",
                NSHMP_BASE, edition, region, lng, lat, distance);
        try {
            return httpGetJson(url);
        } catch (Exception e) {
            log.error("[NSHMP] rate 查询失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /** NSHMP Probability - 泊松概率 */
    public Map<String, Object> nshmpProbability(String edition, String region, double lng, double lat,
                                                 double distance, int timespan) {
        String url = String.format("%s/probability?edition=%s&region=%s&longitude=%f&latitude=%f&distance=%f&timespan=%d",
                NSHMP_BASE, edition, region, lng, lat, distance, timespan);
        try {
            return httpGetJson(url);
        } catch (Exception e) {
            log.error("[NSHMP] probability 查询失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /** NSHMP GMM Spectra - 地震动模型谱 */
    public Map<String, Object> nshmpGmmSpectra(String gmm, double mw, double rjb, double rrup,
                                                double rx, int vs30, String imt) {
        StringBuilder url = new StringBuilder(NSHMP_BASE + "/gmm/spectra");
        url.append("?gmm=").append(gmm).append("&Mw=").append(mw);
        url.append("&rjb=").append(rjb).append("&rrup=").append(rrup).append("&rx=").append(rx);
        url.append("&vs30=").append(vs30);
        if (imt != null) url.append("&imt=").append(imt);
        try {
            return httpGetJson(url.toString());
        } catch (Exception e) {
            log.error("[NSHMP] gmm/spectra 查询失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    // ==================== Seismic Design ====================

    /**
     * 建筑抗震设计参数
     * @param code 规范: ASCE7-22, ASCE7-16, ASCE41-17, NEHRP-2020, IBC-2015 等
     * @param lat 纬度
     * @param lng 经度
     * @param siteClass 场地类别 (A-F)
     * @param riskCategory 风险类别 (I-IV)
     */
    public Map<String, Object> seismicDesign(String code, double lat, double lng,
                                              String siteClass, String riskCategory, String tal) {
        StringBuilder url = new StringBuilder(DESIGN_BASE + "/" + code);
        url.append("/").append(lat).append("/").append(lng);
        if (siteClass != null) url.append("/").append(siteClass);
        if (riskCategory != null) url.append("/").append(riskCategory);
        if (tal != null) url.append("/").append(tal);

        try {
            JSONObject root = httpGetJson(url.toString());
            if (root == null) return Collections.emptyMap();
            return root;
        } catch (Exception e) {
            log.error("[Design] {} 查询失败: {}", code, e.getMessage());
            return Collections.emptyMap();
        }
    }

    // ==================== 查询统计 ====================

    /** 获取 USGS 接口元数据 */
    public Map<String, Object> getMetadata() {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("version", getVersion());
        meta.put("catalogs", getCatalogs());
        meta.put("contributors", getContributors());
        meta.put("supportedDesignCodes", Arrays.asList(
                "ASCE7-22", "ASCE7-16", "ASCE7-10",
                "ASCE41-17", "ASCE41-13",
                "NEHRP-2020", "NEHRP-2015", "NEHRP-2009",
                "IBC-2015", "IBC-2012", "AASHTO-2009"));
        meta.put("supportedNSHMPEditions", Arrays.asList("E2008", "E2014"));
        meta.put("supportedRegions", Arrays.asList("COUS", "WUS", "CEUS"));
        meta.put("supportedIMT", Arrays.asList("PGA", "SA0P2", "SA1P0"));
        meta.put("supportedVS30", Arrays.asList(180, 259, 360, 537, 760, 1150, 2000));
        return meta;
    }

    // ==================== 私有工具方法 ====================

    private Map<String, Object> parseUsgsFeature(JSONObject feat) {
        JSONObject props = feat.getJSONObject("properties");
        JSONObject geom = feat.getJSONObject("geometry");
        if (props == null) return Collections.emptyMap();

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
            eq.put("epochMs", epochMs);
        }

        // USGS 详情字段
        eq.put("alert", props.getString("alert"));
        eq.put("url", props.getString("url"));
        eq.put("detail", props.getString("detail"));
        eq.put("status", props.getString("status"));
        eq.put("felt", props.getInteger("felt"));
        eq.put("tsunami", props.getInteger("tsunami"));
        eq.put("type", props.getString("type"));

        // metrics
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("magnitude", mag);
        metrics.put("magType", props.getString("magType"));
        if (coords != null && coords.size() >= 3) {
            metrics.put("depth", coords.getDouble(2));
        }
        metrics.put("cdi", props.get("cdi"));
        metrics.put("mmi", props.get("mmi"));
        metrics.put("sig", props.get("sig"));
        metrics.put("gap", props.get("dmin"));
        metrics.put("rms", props.getDouble("rms"));
        metrics.put("nst", props.getInteger("nst"));
        eq.put("metrics", metrics);

        // geometry raw
        if (geom != null) {
            Map<String, Object> geometry = new LinkedHashMap<>();
            geometry.put("type", geom.getString("type"));
            if (coords != null) {
                List<Double> coordList = new ArrayList<>();
                for (int i = 0; i < coords.size(); i++) coordList.add(coords.getDouble(i));
                geometry.put("coordinates", coordList);
            }
            eq.put("geometry", geometry);
        }

        return eq;
    }

    private void appendParam(StringBuilder sb, String key, Object value) {
        if (value != null && !"".equals(String.valueOf(value))) {
            sb.append("&").append(key).append("=").append(value);
        }
    }

    private JSONObject httpGetJson(String urlStr) {
        try {
            String raw = restTemplate.getForObject(urlStr, String.class);
            if (raw == null) return null;
            return JSON.parseObject(raw);
        } catch (Exception e) {
            log.debug("[HTTP] GET {} 失败: {}", urlStr, e.getMessage());
            return null;
        }
    }

    private JSONArray httpGetArray(String urlStr) {
        try {
            String raw = restTemplate.getForObject(urlStr, String.class);
            if (raw == null) return null;
            return JSON.parseArray(raw);
        } catch (Exception e) {
            return null;
        }
    }
}
