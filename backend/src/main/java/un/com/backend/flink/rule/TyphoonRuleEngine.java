package un.com.backend.flink.rule;

import org.apache.flink.api.common.state.ListState;
import org.apache.flink.api.common.state.ListStateDescriptor;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.util.Collector;
import un.com.backend.flink.model.AlertEvent;
import un.com.backend.flink.model.DisasterEvent;
import un.com.backend.flink.model.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 台风规则引擎 - 基于 Flink KeyedProcessFunction
 *
 * Key = 台风 ID
 * 维护台风路径状态（ListState 存储最近10个点）
 *
 * 规则1 - 登陆预警: 中心距中国海岸线 <= 200km, 等级 >= TY → RED
 * 规则2 - 影响预警: 中心距监控区域 <= 300km, 等级 >= STS → ORANGE
 * 规则3 - 远洋追踪: 等级 >= TY 且距离 > 500km → YELLOW
 * 规则4 - 路径预测: 最近3点线性外推24h位置，如进入警戒线提前告警
 */
public class TyphoonRuleEngine extends KeyedProcessFunction<String, DisasterEvent, AlertEvent> {
    private static final long serialVersionUID = 1L;

    /** 台风路径状态：存储最近10个点 */
    private ListState<TrackPoint> trackState;

    /**
     * 中国海岸线简化的参考点集合（经纬度）
     * 实际生产应接入高精度海岸线 Shapefile/GeoJSON
     * 这里以主要沿海城市为简化的海岸线参考
     */
    private static final double[][] COASTLINE_POINTS = {
            { 18.2, 109.5 }, // 三亚
            { 20.0, 110.3 }, // 海口
            { 21.5, 111.6 }, // 阳江
            { 22.6, 113.1 }, // 珠海
            { 23.1, 113.3 }, // 广州
            { 23.1, 116.7 }, // 汕头
            { 24.5, 118.1 }, // 厦门
            { 26.1, 119.3 }, // 福州
            { 28.0, 121.2 }, // 温州
            { 30.2, 122.1 }, // 宁波
            { 31.2, 121.5 }, // 上海
            { 34.8, 119.5 }, // 连云港
            { 36.1, 120.4 }, // 青岛
            { 38.4, 118.0 }, // 东营
            { 39.0, 117.7 }, // 天津
            { 40.7, 121.0 }, // 大连
            { 21.5, 121.0 }, // 台湾南端
            { 25.2, 121.5 }, // 台北
    };

    /** 中国范围内的监控城市列表（与开发计划一致） */
    private static final String[][] MONITOR_CITIES = {
            { "北京", "39.9", "116.4" },
            { "上海", "31.2", "121.5" },
            { "成都", "30.6", "104.1" },
            { "昆明", "25.0", "102.7" },
            { "福州", "26.1", "119.3" },
            { "广州", "23.1", "113.3" },
            { "拉萨", "29.6", "91.1" },
            { "乌鲁木齐", "43.8", "87.6" },
            { "兰州", "36.1", "103.8" },
            { "郑州", "34.7", "113.6" },
    };

    private static final double LAND_WARNING_KM = 200.0; // 登陆预警距离
    private static final double IMPACT_WARNING_KM = 300.0; // 影响预警距离
    private static final double DISTANT_TRACKING_KM = 500.0; // 远洋追踪距离
    private static final double TY_WIND_SPEED = 32.7; // 台风级风速阈值 m/s
    private static final double STS_WIND_SPEED = 24.5; // 强热带风暴风速阈值 m/s

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        ListStateDescriptor<TrackPoint> descriptor = new ListStateDescriptor<>("typhoon-track", TrackPoint.class);
        trackState = getRuntimeContext().getListState(descriptor);
    }

    @Override
    public void processElement(DisasterEvent event, Context ctx, Collector<AlertEvent> out) throws Exception {
        if (!"TYPHOON".equals(event.getDisasterCategory()))
            return;
        if (event.getLocation() == null)
            return;

        Double lat = event.getLocation().getLatitude();
        Double lng = event.getLocation().getLongitude();
        Double windSpeed = event.getMetrics() != null ? event.getMetrics().getWindSpeed() : null;
        if (lat == null || lng == null)
            return;

        // 更新轨迹状态
        TrackPoint tp = new TrackPoint();
        tp.latitude = lat;
        tp.longitude = lng;
        tp.windSpeed = windSpeed != null ? windSpeed : 0.0;
        tp.timestamp = System.currentTimeMillis();

        List<TrackPoint> points = new ArrayList<>();
        for (TrackPoint p : trackState.get()) {
            points.add(p);
        }
        points.add(tp);
        // 只保留最近10个点
        while (points.size() > 10) {
            points.remove(0);
        }
        trackState.update(points);

        // 计算距中国海岸线最近距离
        double minCoastDist = computeMinDistance(lat, lng, COASTLINE_POINTS);

        // 计算距最近监控城市距离
        double minCityDist = Double.MAX_VALUE;
        String nearestCity = "";
        for (String[] city : MONITOR_CITIES) {
            double cityLat = Double.parseDouble(city[1]);
            double cityLng = Double.parseDouble(city[2]);
            double dist = computeDistance(lat, lng, cityLat, cityLng);
            if (dist < minCityDist) {
                minCityDist = dist;
                nearestCity = city[0];
            }
        }

        String severity = "YELLOW";
        String alertType = "台风追踪信息";
        String suggestion = "";
        String title = "台风监测中";
        String message = "持续监测";
        int level = 3;
        boolean shouldAlert = false;

        // 规则1：登陆预警
        if (minCoastDist <= LAND_WARNING_KM && windSpeed != null && windSpeed >= TY_WIND_SPEED) {
            severity = "RED";
            level = 1;
            alertType = "台风登陆预警";
            title = String.format("台风%s即将登陆！距海岸线约%.0f公里", event.getLocation().getName(), minCoastDist);
            double landingTimeEst = estimateLandingTime(minCoastDist, points);
            message = String.format("当前台风等级台风级(%.1f m/s)，预计%.0f小时内影响沿海地区，请立即做好防台准备",
                    windSpeed, landingTimeEst);
            suggestion = "启动一级防台应急响应";
            shouldAlert = true;
        }
        // 规则2：影响预警
        else if (minCityDist <= IMPACT_WARNING_KM && windSpeed != null && windSpeed >= STS_WIND_SPEED) {
            severity = "ORANGE";
            level = 2;
            alertType = "台风影响预警";
            title = String.format("台风%s影响%s及周边地区", event.getLocation().getName(), nearestCity);
            message = String.format("台风中心距%s约%.0f公里，等级%.0f m/s，请做好防范", nearestCity, minCityDist, windSpeed);
            suggestion = "启动二级防台应急响应";
            shouldAlert = true;
        }
        // 规则3：远洋追踪
        else if (windSpeed != null && windSpeed >= TY_WIND_SPEED && minCoastDist > DISTANT_TRACKING_KM) {
            severity = "YELLOW";
            level = 3;
            alertType = "台风追踪信息";
            title = String.format("台风%s远洋活动追踪", event.getLocation().getName());
            message = String.format("台风中心距中国海岸线约%.0f公里，等级%.0f m/s，暂无直接影响", minCoastDist, windSpeed);
            suggestion = "持续追踪";
            shouldAlert = true;
        }
        // 规则4：路径预测
        else {
            double[] predicted = predictPosition(points, 24);
            if (predicted != null) {
                double predictedDist = computeMinDistance(predicted[0], predicted[1], COASTLINE_POINTS);
                if (predictedDist <= LAND_WARNING_KM && windSpeed != null && windSpeed >= TY_WIND_SPEED) {
                    severity = "ORANGE";
                    level = 2;
                    alertType = "台风路径预测预警";
                    title = String.format("台风%s预测将接近中国沿海", event.getLocation().getName());
                    message = String.format("据路径预测，未来24小时台风中心可能进入距海岸线%.0f公里范围，请提前防范", predictedDist);
                    suggestion = "提前启动二级防台预警";
                    shouldAlert = true;
                }
            }

            if (!shouldAlert && windSpeed != null && windSpeed >= TY_WIND_SPEED) {
                severity = "YELLOW";
                level = 3;
                alertType = "台风追踪信息";
                title = String.format("台风%s监测中", event.getLocation().getName());
                message = String.format("风速%.0f m/s，距最近海岸约%.0f公里，持续监测", windSpeed, minCoastDist);
                suggestion = "持续监测";
                shouldAlert = true;
            }
        }

        if (shouldAlert) {
            AlertEvent alert = new AlertEvent();
            alert.setAlertId(UUID.randomUUID().toString());
            alert.setEventId(event.getEventId());
            alert.setDisasterCategory("TYPHOON");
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
            alert.setTsunamiRisk(false);
            out.collect(alert);
        }
    }

    /** 估算登陆时间（小时），基于最近移动速度 */
    private double estimateLandingTime(double distanceKm, List<TrackPoint> points) {
        if (points.size() < 2)
            return distanceKm / 15.0; // 默认假设 15 km/h
        // 取最近两个点计算移动速率
        TrackPoint p1 = points.get(points.size() - 2);
        TrackPoint p2 = points.get(points.size() - 1);
        double distMoved = computeDistance(p1.latitude, p1.longitude, p2.latitude, p2.longitude);
        long timeDiffMs = p2.timestamp - p1.timestamp;
        double hoursDiff = timeDiffMs / (1000.0 * 3600.0);
        if (hoursDiff <= 0 || distMoved <= 0)
            return distanceKm / 15.0;
        double speedKmh = distMoved / hoursDiff;
        return speedKmh > 0 ? distanceKm / speedKmh : distanceKm / 15.0;
    }

    /** 线性外推预测未来 hoursAhead 小时后的位置 */
    private double[] predictPosition(List<TrackPoint> points, int hoursAhead) {
        if (points.size() < 3)
            return null;
        // 取最近3个点做简单线性回归
        int n = Math.min(points.size(), 3);
        double sumT = 0, sumLat = 0, sumLng = 0, sumTT = 0, sumTLat = 0, sumTLng = 0;

        TrackPoint last = points.get(points.size() - 1);
        double baseTime = last.timestamp;

        int startIdx = points.size() - n;
        for (int i = startIdx; i < points.size(); i++) {
            TrackPoint p = points.get(i);
            double t = (p.timestamp - baseTime) / (1000.0 * 3600.0); // 小时
            sumT += t;
            sumLat += p.latitude;
            sumLng += p.longitude;
            sumTT += t * t;
            sumTLat += t * p.latitude;
            sumTLng += t * p.longitude;
        }

        double denom = n * sumTT - sumT * sumT;
        if (Math.abs(denom) < 1e-9)
            return null;

        double latSlope = (n * sumTLat - sumT * sumLat) / denom;
        double lngSlope = (n * sumTLng - sumT * sumLng) / denom;

        double predLat = last.latitude + latSlope * hoursAhead;
        double predLng = last.longitude + lngSlope * hoursAhead;

        return new double[] { predLat, predLng };
    }

    /** 计算点到海岸线参考点的最短距离 */
    private double computeMinDistance(double lat, double lng, double[][] points) {
        double min = Double.MAX_VALUE;
        for (double[] p : points) {
            double d = computeDistance(lat, lng, p[0], p[1]);
            if (d < min)
                min = d;
        }
        return min;
    }

    /** Haversine 公式 */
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

    // ---- TrackPoint POJO ----
    public static class TrackPoint {
        public double latitude;
        public double longitude;
        public double windSpeed;
        public long timestamp;
    }
}
