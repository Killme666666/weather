package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * 和风天气 API 服务
 * 涵盖: 城市搜索、天气、空气质量、天文、历史数据
 */
@Slf4j
@Service
public class QWeatherService {

    @Value("${qweather.key}")
    private String qweatherKey;

    @Value("${qweather.host:api.qweather.com}")
    private String qweatherHost;

    private final RestTemplate restTemplate;

    public QWeatherService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    private String base() {
        return "https://" + qweatherHost;
    }

    private String auth() {
        return "&key=" + qweatherKey;
    }

    // ==================== Geo 城市搜索 ====================

    /** 城市搜索 (模糊/经纬度反查/LocationID) */
    public JSONObject cityLookup(String location, String adm, String range, Integer number) {
        StringBuilder url = new StringBuilder(base() + "/geo/v2/city/lookup?location=" + location + auth());
        if (adm != null)
            url.append("&adm=").append(adm);
        if (range != null)
            url.append("&range=").append(range);
        if (number != null)
            url.append("&number=").append(number);
        return httpGet(url.toString());
    }

    /** 热门城市 */
    public JSONObject topCities(String range, Integer number) {
        StringBuilder url = new StringBuilder(base() + "/geo/v2/city/top?" + auth().substring(1));
        if (range != null)
            url.append("&range=").append(range);
        if (number != null)
            url.append("&number=").append(number);
        return httpGet(url.toString());
    }

    /** POI 搜索 */
    public JSONObject poiLookup(String location, String type, String city, Integer number) {
        StringBuilder url = new StringBuilder(
                base() + "/geo/v2/poi/lookup?location=" + location + "&type=" + type + auth());
        if (city != null)
            url.append("&city=").append(city);
        if (number != null)
            url.append("&number=").append(number);
        return httpGet(url.toString());
    }

    // ==================== 天气 ====================

    /** 实时天气 */
    public JSONObject weatherNow(String location) {
        return httpGet(base() + "/v7/weather/now?location=" + location + auth());
    }

    /** 每日预报 (3d/7d/10d/15d/30d) */
    public JSONObject weatherDaily(String location, String days) {
        return httpGet(base() + "/v7/weather/" + days + "?location=" + location + auth());
    }

    /** 逐小时预报 (24h/72h/168h) */
    public JSONObject weatherHourly(String location, String hours) {
        return httpGet(base() + "/v7/weather/" + hours + "?location=" + location + auth());
    }

    /** 格点实时天气 (经纬度) */
    public JSONObject gridWeatherNow(String lngLat) {
        return httpGet(base() + "/v7/grid-weather/now?location=" + lngLat + auth());
    }

    /** 格点每日预报 (3d/7d) */
    public JSONObject gridWeatherDaily(String lngLat, String days) {
        return httpGet(base() + "/v7/grid-weather/" + days + "?location=" + lngLat + auth());
    }

    /** 格点逐小时预报 (24h/72h) */
    public JSONObject gridWeatherHourly(String lngLat, String hours) {
        return httpGet(base() + "/v7/grid-weather/" + hours + "?location=" + lngLat + auth());
    }

    /** 分钟级降水 */
    public JSONObject minutelyPrecip(String lngLat) {
        return httpGet(base() + "/v7/minutely/5m?location=" + lngLat + auth());
    }

    /** 天气预警 (经纬度) */
    public JSONObject weatherAlert(double lat, double lng) {
        return httpGet(base() + "/weatheralert/v1/current/" + lat + "/" + lng + auth());
    }

    /** 天气指数 (1d/3d, type 逗号分隔) */
    public JSONObject weatherIndices(String location, String days, String type) {
        StringBuilder url = new StringBuilder(base() + "/v7/indices/" + days + "?location=" + location + auth());
        if (type != null)
            url.append("&type=").append(type);
        return httpGet(url.toString());
    }

    // ==================== 空气质量 ====================

    /** 实时空气质量 (经纬度) */
    public JSONObject airCurrent(double lat, double lng) {
        return httpGet(base() + "/airquality/v1/current/" + lat + "/" + lng + auth());
    }

    /** 空气质量小时预报 */
    public JSONObject airHourly(double lat, double lng) {
        return httpGet(base() + "/airquality/v1/hourly/" + lat + "/" + lng + auth());
    }

    /** 空气质量每日预报 */
    public JSONObject airDaily(double lat, double lng) {
        return httpGet(base() + "/airquality/v1/daily/" + lat + "/" + lng + auth());
    }

    /** 监测站数据 */
    public JSONObject airStation(String locationId) {
        return httpGet(base() + "/airquality/v1/station/" + locationId + auth());
    }

    // ==================== 历史数据 ====================

    /** 天气时光机 (最近10天) */
    public JSONObject historicalWeather(String location, String date) {
        return httpGet(base() + "/v7/historical/weather?location=" + location + "&date=" + date + auth());
    }

    /** 空气质量时光机 */
    public JSONObject historicalAir(String location, String date) {
        return httpGet(base() + "/v7/historical/air?location=" + location + "&date=" + date + auth());
    }

    // ==================== 天文 ====================

    /** 日出日落 */
    public JSONObject sun(String location, String date) {
        return httpGet(base() + "/v7/astronomy/sun?location=" + location + "&date=" + date + auth());
    }

    /** 月升月落和月相 */
    public JSONObject moon(String location, String date) {
        return httpGet(base() + "/v7/astronomy/moon?location=" + location + "&date=" + date + auth());
    }

    /** 太阳高度角 */
    public JSONObject solarElevation(String lngLat, String date, String time, String tz, String alt) {
        StringBuilder url = new StringBuilder(base()
                + "/v7/astronomy/solar-elevation-angle?location=" + lngLat + "&date=" + date + "&time=" + time
                + auth());
        if (tz != null)
            url.append("&tz=").append(tz);
        if (alt != null)
            url.append("&alt=").append(alt);
        return httpGet(url.toString());
    }

    // ==================== 工具 ====================

    private JSONObject httpGet(String url) {
        try {
            String raw = restTemplate.getForObject(url, String.class);
            if (raw == null)
                return null;
            return JSON.parseObject(raw);
        } catch (Exception e) {
            log.debug("[QWeather] HTTP GET {} 失败: {}", url, e.getMessage());
            return null;
        }
    }
}
