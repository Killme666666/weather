package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.*;
import org.apache.hadoop.hbase.util.Bytes;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import un.com.backend.dto.AlertVO;
import un.com.backend.dto.DisasterEventVO;
import un.com.backend.dto.MonitorRegionVO;

import java.util.*;
import java.util.stream.Collectors;

/**
 * HBase 灾害数据仓库
 * 操作 disaster:event / disaster:alert / disaster:typhoon_track /
 * disaster:weather_warning / disaster:monitor_region
 */
@Slf4j
@Service
public class DisasterRepository {

    @Autowired(required = false)
    private Connection hbaseConnection;

    private static final byte[] CF_INFO = Bytes.toBytes("info");
    private static final byte[] CF_LOCATION = Bytes.toBytes("location");
    private static final byte[] CF_METRICS = Bytes.toBytes("metrics");
    private static final byte[] CF_PREDICTION = Bytes.toBytes("prediction");
    private static final byte[] CF_RELATION = Bytes.toBytes("relation");
    private static final byte[] CF_GEO = Bytes.toBytes("geo");
    private static final byte[] CF_POSITION = Bytes.toBytes("position");

    // ==================== 预警查询 ====================

    /** 查询当前生效的告警 */
    public List<AlertVO> findActiveAlerts(String category, String severity, String region) {
        return scanAlerts("disaster:alert", category, severity, region, "ACTIVE", null);
    }

    /** 查询告警详情 */
    public AlertVO findAlertById(String alertId) {
        Result result = getRow("disaster:alert", alertId);
        return result != null ? parseAlert(result) : null;
    }

    /** 确认告警 */
    public boolean acknowledgeAlert(String alertId) {
        try {
            Table table = getTable("disaster:alert");
            if (table == null)
                return false;
            Put put = new Put(Bytes.toBytes(alertId));
            put.addColumn(CF_INFO, Bytes.toBytes("status"), Bytes.toBytes("ACKNOWLEDGED"));
            put.addColumn(CF_INFO, Bytes.toBytes("updatedTime"),
                    Bytes.toBytes(java.time.ZonedDateTime.now().toString()));
            table.put(put);
            return true;
        } catch (Exception e) {
            log.error("确认告警失败: {}", e.getMessage());
            return false;
        }
    }

    /** 查询历史告警 */
    public List<AlertVO> findAlertHistory(String startTime, String endTime, int page, int size) {
        return scanAlerts("disaster:alert", null, null, null, null,
                startTime != null && endTime != null ? new String[] { startTime, endTime } : null);
    }

    // ==================== 地震查询 ====================

    /** 最近24h地震 */
    public List<DisasterEventVO> findRecentEarthquakes(Double minMagnitude, Double maxRadiusKm, Double lat,
            Double lng) {
        List<DisasterEventVO> events = scanEvents("disaster:event", "EARTHQUAKE");
        return events.stream().filter(e -> {
            if (minMagnitude != null && e.getMetrics() != null) {
                Object mag = e.getMetrics().get("magnitude");
                if (mag instanceof Number && ((Number) mag).doubleValue() < minMagnitude)
                    return false;
            }
            if (maxRadiusKm != null && lat != null && lng != null && e.getLocation() != null) {
                double dist = haversine(lat, lng,
                        e.getLocation().getLatitude() != null ? e.getLocation().getLatitude() : 0,
                        e.getLocation().getLongitude() != null ? e.getLocation().getLongitude() : 0);
                if (dist > maxRadiusKm)
                    return false;
            }
            return true;
        }).collect(Collectors.toList());
    }

    /** 地震详情 */
    public DisasterEventVO findEarthquakeById(String eventId) {
        Result result = getRow("disaster:event", eventId);
        return result != null ? parseEvent(result) : null;
    }

    // ==================== 台风查询 ====================

    /** 活跃台风列表 */
    public List<DisasterEventVO> findActiveTyphoons() {
        return scanEvents("disaster:event", "TYPHOON");
    }

    /** 台风路径点 */
    public List<Map<String, Object>> findTyphoonTrack(String typhoonId) {
        List<Map<String, Object>> tracks = new ArrayList<>();
        try {
            Table table = getTable("disaster:typhoon_track");
            if (table == null)
                return tracks;
            Scan scan = new Scan();
            scan.setRowPrefixFilter(Bytes.toBytes(typhoonId));
            scan.setReversed(true);
            scan.setLimit(50);
            try (ResultScanner scanner = table.getScanner(scan)) {
                for (Result r : scanner) {
                    Map<String, Object> point = new HashMap<>();
                    point.put("typhoonId", str(r, CF_INFO, "typhoonId"));
                    point.put("name", str(r, CF_INFO, "name"));
                    point.put("timestamp", str(r, CF_INFO, "timestamp"));
                    String lat = str(r, CF_POSITION, "lat");
                    String lng = str(r, CF_POSITION, "lng");
                    if (lat != null)
                        point.put("latitude", Double.parseDouble(lat));
                    if (lng != null)
                        point.put("longitude", Double.parseDouble(lng));
                    String ws = str(r, CF_INFO, "windSpeed");
                    if (ws != null)
                        point.put("windSpeed", Double.parseDouble(ws));
                    tracks.add(point);
                }
            }
        } catch (Exception e) {
            log.error("查询台风路径失败: {}", e.getMessage());
        }
        return tracks;
    }

    // ==================== 气象预警查询 ====================

    /** 生效气象预警 */
    public List<DisasterEventVO> findActiveWarnings(String type, String severity) {
        return scanEvents("disaster:weather_warning", null);
    }

    /** 历史预警 */
    public List<DisasterEventVO> findWarningHistory(String startTime, String endTime, int page, int size) {
        return scanEvents("disaster:weather_warning", null);
    }

    // ==================== 统计 ====================

    /** 今日总览 */
    public Map<String, Object> getOverview() {
        Map<String, Object> overview = new HashMap<>();
        List<DisasterEventVO> events = scanEvents("disaster:event", null);
        List<AlertVO> alerts = scanAlerts("disaster:alert", null, null, null, "ACTIVE", null);

        overview.put("todayEventCount", events.size());
        overview.put("activeAlertCount", alerts.size());
        overview.put("redAlertCount", alerts.stream().filter(a -> "RED".equals(a.getSeverity())).count());
        overview.put("orangeAlertCount", alerts.stream().filter(a -> "ORANGE".equals(a.getSeverity())).count());
        overview.put("yellowAlertCount", alerts.stream().filter(a -> "YELLOW".equals(a.getSeverity())).count());
        overview.put("todayEarthquakeCount",
                events.stream().filter(e -> "EARTHQUAKE".equals(e.getDisasterCategory())).count());
        overview.put("activeTyphoonCount",
                events.stream().filter(e -> "TYPHOON".equals(e.getDisasterCategory())).count());
        overview.put("activeWarningCount",
                events.stream().filter(e -> !"EARTHQUAKE".equals(e.getDisasterCategory())
                        && !"TYPHOON".equals(e.getDisasterCategory())).count());
        return overview;
    }

    /** 趋势数据（最近 N 天） */
    public List<Map<String, Object>> getTrend(int days) {
        // 简化实现：返回每日统计
        List<Map<String, Object>> trend = new ArrayList<>();
        java.time.LocalDate today = java.time.LocalDate.now();
        for (int i = days - 1; i >= 0; i--) {
            Map<String, Object> day = new HashMap<>();
            day.put("date", today.minusDays(i).toString());
            day.put("eventCount", 0);
            day.put("alertCount", 0);
            trend.add(day);
        }
        return trend;
    }

    // ==================== Map 返回通用查询（供 Controller 使用）====================

    /** 按条件查询地震事件，返回通用 Map */
    public List<Map<String, Object>> queryEarthquakes(Double minMagnitude) {
        List<Map<String, Object>> events = scanEventsToMap("disaster:event", "EARTHQUAKE");
        if (minMagnitude != null) {
            events.removeIf(e -> {
                Object mag = e.get("magnitude");
                return mag instanceof Number && ((Number) mag).doubleValue() < minMagnitude;
            });
        }
        return events;
    }

    /** 获取单个地震事件 */
    public Map<String, Object> getEventById(String eventId) {
        Result result = getRow("disaster:event", eventId);
        return result != null ? parseEventToMap(result) : null;
    }

    /** 按条件查询告警 */
    public List<Map<String, Object>> queryAlerts(String category, String severity, String status) {
        return scanAlertsToMap("disaster:alert", category, severity, status);
    }

    /** 查找活跃台风 */
    public List<Map<String, Object>> queryTyphoons() {
        return scanEventsToMap("disaster:event", "TYPHOON");
    }

    /** 查询台风路径（委托已有实现） */
    public List<Map<String, Object>> queryTyphoonTrack(String typhoonId) {
        return findTyphoonTrack(typhoonId);
    }

    /** 获取单个告警详情 */
    public Map<String, Object> getAlertById(String alertId) {
        Result result = getRow("disaster:alert", alertId);
        return result != null ? parseAlertToMap(result) : null;
    }

    // ==================== 监控区域管理 ====================

    public List<MonitorRegionVO> findAllRegions() {
        List<MonitorRegionVO> regions = new ArrayList<>();
        try {
            Table table = getTable("disaster:monitor_region");
            if (table == null)
                return regions;
            try (ResultScanner scanner = table.getScanner(new Scan())) {
                for (Result r : scanner) {
                    MonitorRegionVO vo = new MonitorRegionVO();
                    vo.setRegionId(Bytes.toString(r.getRow()));
                    vo.setName(str(r, CF_INFO, "name"));
                    vo.setDescription(str(r, CF_INFO, "description"));
                    String lat = str(r, CF_GEO, "centerLat");
                    String lng = str(r, CF_GEO, "centerLng");
                    String radius = str(r, CF_GEO, "radiusKm");
                    if (lat != null)
                        vo.setCenterLat(Double.parseDouble(lat));
                    if (lng != null)
                        vo.setCenterLng(Double.parseDouble(lng));
                    if (radius != null)
                        vo.setRadiusKm(Double.parseDouble(radius));
                    regions.add(vo);
                }
            }
        } catch (Exception e) {
            log.error("查询监控区域失败: {}", e.getMessage());
        }
        return regions;
    }

    public boolean saveRegion(MonitorRegionVO region) {
        try {
            Table table = getTable("disaster:monitor_region");
            if (table == null)
                return false;
            String rowKey = region.getRegionId() != null ? region.getRegionId() : UUID.randomUUID().toString();
            Put put = new Put(Bytes.toBytes(rowKey));
            if (region.getName() != null)
                put.addColumn(CF_INFO, Bytes.toBytes("name"), Bytes.toBytes(region.getName()));
            if (region.getDescription() != null)
                put.addColumn(CF_INFO, Bytes.toBytes("description"), Bytes.toBytes(region.getDescription()));
            if (region.getCenterLat() != null)
                put.addColumn(CF_GEO, Bytes.toBytes("centerLat"), Bytes.toBytes(String.valueOf(region.getCenterLat())));
            if (region.getCenterLng() != null)
                put.addColumn(CF_GEO, Bytes.toBytes("centerLng"), Bytes.toBytes(String.valueOf(region.getCenterLng())));
            if (region.getRadiusKm() != null)
                put.addColumn(CF_GEO, Bytes.toBytes("radiusKm"), Bytes.toBytes(String.valueOf(region.getRadiusKm())));
            table.put(put);
            return true;
        } catch (Exception e) {
            log.error("保存监控区域失败: {}", e.getMessage());
            return false;
        }
    }

    // ==================== 内部工具 ====================

    private List<AlertVO> scanAlerts(String tableName, String category, String severity, String region, String status,
            String[] timeRange) {
        List<AlertVO> alerts = new ArrayList<>();
        try {
            Table table = getTable(tableName);
            if (table == null)
                return alerts;
            try (ResultScanner scanner = table.getScanner(new Scan())) {
                for (Result r : scanner) {
                    AlertVO a = parseAlert(r);
                    if (a == null)
                        continue;
                    if (category != null && !category.equals(a.getDisasterCategory()))
                        continue;
                    if (severity != null && !severity.equals(a.getSeverity()))
                        continue;
                    if (status != null && !status.equals(a.getStatus()))
                        continue;
                    alerts.add(a);
                }
            }
        } catch (Exception e) {
            log.error("扫描告警失败: {}", e.getMessage());
        }
        return alerts;
    }

    private List<DisasterEventVO> scanEvents(String tableName, String category) {
        List<DisasterEventVO> events = new ArrayList<>();
        try {
            Table table = getTable(tableName);
            if (table == null)
                return events;
            try (ResultScanner scanner = table.getScanner(new Scan())) {
                for (Result r : scanner) {
                    DisasterEventVO e = parseEvent(r);
                    if (e == null)
                        continue;
                    if (category != null && !category.equals(e.getDisasterCategory()))
                        continue;
                    events.add(e);
                }
            }
        } catch (Exception ex) {
            log.error("扫描事件失败: {}", ex.getMessage());
        }
        return events;
    }

    private Result getRow(String tableName, String rowKey) {
        try {
            Table table = getTable(tableName);
            if (table == null)
                return null;
            Get get = new Get(Bytes.toBytes(rowKey));
            return table.get(get);
        } catch (Exception e) {
            log.error("读取行失败: {}", e.getMessage());
            return null;
        }
    }

    private AlertVO parseAlert(Result r) {
        try {
            AlertVO a = new AlertVO();
            a.setAlertId(Bytes.toString(r.getRow()));
            a.setEventId(str(r, CF_INFO, "eventId"));
            a.setDisasterCategory(str(r, CF_INFO, "disasterCategory"));
            a.setAlertType(str(r, CF_INFO, "alertType"));
            a.setSeverity(str(r, CF_INFO, "severity"));
            a.setTitle(str(r, CF_INFO, "title"));
            a.setMessage(str(r, CF_INFO, "message"));
            a.setSuggestion(str(r, CF_INFO, "suggestion"));
            a.setOccurrenceTime(str(r, CF_INFO, "occurrenceTime"));
            a.setAlertTime(str(r, CF_INFO, "alertTime"));
            a.setStatus(str(r, CF_INFO, "status"));
            a.setUpdatedTime(str(r, CF_INFO, "updatedTime"));

            String level = str(r, CF_INFO, "level");
            if (level != null)
                a.setLevel(Integer.parseInt(level));
            String tsunami = str(r, CF_INFO, "tsunamiRisk");
            if (tsunami != null)
                a.setTsunamiRisk(Boolean.parseBoolean(tsunami));

            // location
            DisasterEventVO.LocationVO loc = new DisasterEventVO.LocationVO();
            loc.setName(str(r, CF_LOCATION, "name"));
            String lng = str(r, CF_LOCATION, "lng");
            String lat = str(r, CF_LOCATION, "lat");
            if (lng != null)
                loc.setLongitude(Double.parseDouble(lng));
            if (lat != null)
                loc.setLatitude(Double.parseDouble(lat));
            loc.setCity(str(r, CF_LOCATION, "city"));
            loc.setProvince(str(r, CF_LOCATION, "province"));
            a.setLocation(loc);

            return a;
        } catch (Exception e) {
            return null;
        }
    }

    private DisasterEventVO parseEvent(Result r) {
        try {
            DisasterEventVO e = new DisasterEventVO();
            e.setEventId(Bytes.toString(r.getRow()));
            e.setSource(str(r, CF_INFO, "source"));
            e.setDisasterCategory(str(r, CF_INFO, "disasterCategory"));
            e.setDisasterName(str(r, CF_INFO, "disasterName"));
            e.setSeverity(str(r, CF_INFO, "severity"));
            String level = str(r, CF_INFO, "level");
            if (level != null)
                e.setLevel(Integer.parseInt(level));
            e.setOccurrenceTime(str(r, CF_INFO, "occurrenceTime"));

            // location
            DisasterEventVO.LocationVO loc = new DisasterEventVO.LocationVO();
            loc.setName(str(r, CF_LOCATION, "name"));
            String lng = str(r, CF_LOCATION, "lng");
            String lat = str(r, CF_LOCATION, "lat");
            if (lng != null)
                loc.setLongitude(Double.parseDouble(lng));
            if (lat != null)
                loc.setLatitude(Double.parseDouble(lat));
            loc.setCountry(str(r, CF_LOCATION, "country"));
            loc.setProvince(str(r, CF_LOCATION, "province"));
            loc.setCity(str(r, CF_LOCATION, "city"));
            loc.setDistrict(str(r, CF_LOCATION, "district"));
            e.setLocation(loc);

            // validTime
            String vStart = str(r, CF_INFO, "validStart");
            if (vStart != null) {
                DisasterEventVO.ValidTimeVO vt = new DisasterEventVO.ValidTimeVO();
                vt.setStart(vStart);
                vt.setEnd(str(r, CF_INFO, "validEnd"));
                e.setValidTime(vt);
            }

            // metrics
            Map<String, Object> metrics = new HashMap<>();
            addMetric(r, metrics, "magnitude");
            addMetric(r, metrics, "depth");
            addMetric(r, metrics, "windSpeed");
            addMetric(r, metrics, "rainfall");
            addMetric(r, metrics, "temperature");
            addMetric(r, metrics, "visibility");
            String aqi = str(r, CF_METRICS, "aqi");
            if (aqi != null)
                metrics.put("aqi", Integer.parseInt(aqi));
            if (!metrics.isEmpty())
                e.setMetrics(metrics);

            return e;
        } catch (Exception ex) {
            return null;
        }
    }

    private void addMetric(Result r, Map<String, Object> map, String key) {
        String v = str(r, CF_METRICS, key);
        if (v != null)
            map.put(key, Double.parseDouble(v));
    }

    public boolean deleteRegion(String regionId) {
        try {
            Table table = getTable("disaster:monitor_region");
            if (table == null)
                return false;
            table.delete(new Delete(Bytes.toBytes(regionId)));
            return true;
        } catch (Exception e) {
            log.error("删除监控区域失败: {}", e.getMessage());
            return false;
        }
    }

    private Table getTable(String tableName) {
        if (hbaseConnection == null)
            return null;
        try {
            return hbaseConnection.getTable(TableName.valueOf(tableName));
        } catch (Exception e) {
            return null;
        }
    }

    private String str(Result r, byte[] family, String col) {
        byte[] val = r.getValue(family, Bytes.toBytes(col));
        return val != null ? Bytes.toString(val) : null;
    }

    // ==================== Map 转换辅助方法 ====================

    /** 扫描事件表，返回通用 Map 列表 */
    private List<Map<String, Object>> scanEventsToMap(String tableName, String category) {
        List<Map<String, Object>> list = new ArrayList<>();
        try {
            Table table = getTable(tableName);
            if (table == null)
                return list;
            try (ResultScanner scanner = table.getScanner(new Scan())) {
                for (Result r : scanner) {
                    Map<String, Object> e = parseEventToMap(r);
                    if (e == null)
                        continue;
                    if (category != null && !category.equals(e.get("disasterCategory")))
                        continue;
                    list.add(e);
                }
            }
        } catch (Exception ex) {
            log.error("扫描事件失败: {}", ex.getMessage());
        }
        return list;
    }

    /** 扫描告警表，返回通用 Map 列表 */
    private List<Map<String, Object>> scanAlertsToMap(String tableName, String category, String severity,
            String status) {
        List<Map<String, Object>> list = new ArrayList<>();
        try {
            Table table = getTable(tableName);
            if (table == null)
                return list;
            try (ResultScanner scanner = table.getScanner(new Scan())) {
                for (Result r : scanner) {
                    Map<String, Object> a = parseAlertToMap(r);
                    if (a == null)
                        continue;
                    if (category != null && !category.equals(a.get("disasterCategory")))
                        continue;
                    if (severity != null && !severity.equals(a.get("severity")))
                        continue;
                    if (status != null && !status.equals(a.get("status")))
                        continue;
                    list.add(a);
                }
            }
        } catch (Exception ex) {
            log.error("扫描告警失败: {}", ex.getMessage());
        }
        return list;
    }

    /** 将 HBase Result 转为事件 Map */
    private Map<String, Object> parseEventToMap(Result r) {
        try {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("eventId", Bytes.toString(r.getRow()));
            e.put("source", str(r, CF_INFO, "source"));
            e.put("disasterCategory", str(r, CF_INFO, "disasterCategory"));
            e.put("disasterName", str(r, CF_INFO, "disasterName"));
            e.put("severity", str(r, CF_INFO, "severity"));
            String level = str(r, CF_INFO, "level");
            if (level != null)
                e.put("level", Integer.parseInt(level));
            e.put("occurrenceTime", str(r, CF_INFO, "occurrenceTime"));

            Map<String, Object> loc = new LinkedHashMap<>();
            loc.put("name", str(r, CF_LOCATION, "name"));
            String lng = str(r, CF_LOCATION, "lng");
            String lat = str(r, CF_LOCATION, "lat");
            if (lng != null)
                loc.put("longitude", Double.parseDouble(lng));
            if (lat != null)
                loc.put("latitude", Double.parseDouble(lat));
            loc.put("country", str(r, CF_LOCATION, "country"));
            loc.put("province", str(r, CF_LOCATION, "province"));
            loc.put("city", str(r, CF_LOCATION, "city"));
            loc.put("district", str(r, CF_LOCATION, "district"));
            e.put("location", loc);

            String vStart = str(r, CF_INFO, "validStart");
            if (vStart != null) {
                Map<String, Object> vt = new LinkedHashMap<>();
                vt.put("start", vStart);
                vt.put("end", str(r, CF_INFO, "validEnd"));
                e.put("validTime", vt);
            }

            Map<String, Object> metrics = new LinkedHashMap<>();
            String mag = str(r, CF_METRICS, "magnitude");
            if (mag != null) {
                double magVal = Double.parseDouble(mag);
                metrics.put("magnitude", magVal);
                e.put("magnitude", magVal);
            }
            String depth = str(r, CF_METRICS, "depth");
            if (depth != null)
                metrics.put("depth", Double.parseDouble(depth));
            String ws = str(r, CF_METRICS, "windSpeed");
            if (ws != null)
                metrics.put("windSpeed", Double.parseDouble(ws));
            String rf = str(r, CF_METRICS, "rainfall");
            if (rf != null)
                metrics.put("rainfall", Double.parseDouble(rf));
            String temp = str(r, CF_METRICS, "temperature");
            if (temp != null)
                metrics.put("temperature", Double.parseDouble(temp));
            String vis = str(r, CF_METRICS, "visibility");
            if (vis != null)
                metrics.put("visibility", Double.parseDouble(vis));
            String aqi = str(r, CF_METRICS, "aqi");
            if (aqi != null) {
                metrics.put("aqi", Integer.parseInt(aqi));
                e.put("aqi", Integer.parseInt(aqi));
            }
            if (!metrics.isEmpty())
                e.put("metrics", metrics);

            return e;
        } catch (Exception ex) {
            return null;
        }
    }

    /** 将 HBase Result 转为告警 Map */
    private Map<String, Object> parseAlertToMap(Result r) {
        try {
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("alertId", Bytes.toString(r.getRow()));
            a.put("eventId", str(r, CF_INFO, "eventId"));
            a.put("disasterCategory", str(r, CF_INFO, "disasterCategory"));
            a.put("alertType", str(r, CF_INFO, "alertType"));
            a.put("severity", str(r, CF_INFO, "severity"));
            String level = str(r, CF_INFO, "level");
            if (level != null)
                a.put("level", Integer.parseInt(level));
            a.put("title", str(r, CF_INFO, "title"));
            a.put("message", str(r, CF_INFO, "message"));
            a.put("suggestion", str(r, CF_INFO, "suggestion"));
            a.put("occurrenceTime", str(r, CF_INFO, "occurrenceTime"));
            a.put("alertTime", str(r, CF_INFO, "alertTime"));
            a.put("status", str(r, CF_INFO, "status"));
            a.put("updatedTime", str(r, CF_INFO, "updatedTime"));
            String tsunami = str(r, CF_INFO, "tsunamiRisk");
            if (tsunami != null)
                a.put("tsunamiRisk", Boolean.parseBoolean(tsunami));

            Map<String, Object> loc = new LinkedHashMap<>();
            loc.put("name", str(r, CF_LOCATION, "name"));
            String lng = str(r, CF_LOCATION, "lng");
            String lat = str(r, CF_LOCATION, "lat");
            if (lng != null)
                loc.put("longitude", Double.parseDouble(lng));
            if (lat != null)
                loc.put("latitude", Double.parseDouble(lat));
            loc.put("city", str(r, CF_LOCATION, "city"));
            loc.put("province", str(r, CF_LOCATION, "province"));
            a.put("location", loc);

            return a;
        } catch (Exception ex) {
            return null;
        }
    }

    private double haversine(double lat1, double lng1, double lat2, double lng2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                        * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
