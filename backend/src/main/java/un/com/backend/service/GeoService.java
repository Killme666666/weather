package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 百度地图地理编码服务
 * 正向地理编码：keyword → lat/lng
 * 逆地理编码：lat/lng → address
 * 内存缓存（因无 Redis）
 */
@Slf4j
@Service
public class GeoService {

    @Value("${baidu.ak}")
    private String baiduAk;

    private static final String GEOCODING_URL = "https://api.map.baidu.com/geocoding/v3/";
    private static final String REVERSE_GEOCODING_URL = "https://api.map.baidu.com/reverse_geocoding/v3/";

    /** 内存缓存 */
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private static final long CACHE_TTL_MS = 30 * 60 * 1000; // 30分钟

    /**
     * 正向地理编码：根据关键字搜索地点
     */
    public List<Map<String, Object>> searchLocation(String keyword) {
        String cacheKey = "search:" + keyword;
        CacheEntry cached = cache.get(cacheKey);
        if (cached != null && System.currentTimeMillis() - cached.timestamp < CACHE_TTL_MS) {
            return (List<Map<String, Object>>) cached.data;
        }

        try {
            String urlStr = GEOCODING_URL + "?address=" + URLEncoder.encode(keyword, "UTF-8")
                    + "&output=json&ak=" + baiduAk;
            JSONObject response = httpGet(urlStr);
            if (response == null || response.getInteger("status") != 0)
                return Collections.emptyList();

            JSONObject result = response.getJSONObject("result");
            if (result == null)
                return Collections.emptyList();

            Map<String, Object> item = new HashMap<>();
            item.put("name", keyword);
            if (result.getJSONObject("location") != null) {
                item.put("latitude", result.getJSONObject("location").getDouble("lat"));
                item.put("longitude", result.getJSONObject("location").getDouble("lng"));
            }
            item.put("address", result.getString("formatted_address"));
            item.put("province", result.getString("province"));
            item.put("city", result.getString("city"));
            item.put("district", result.getString("district"));

            List<Map<String, Object>> results = Collections.singletonList(item);
            cache.put(cacheKey, new CacheEntry(results));
            return results;
        } catch (Exception e) {
            log.error("地理编码失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 逆地理编码：根据经纬度获取地址
     */
    public Map<String, Object> reverseGeocode(double lat, double lng) {
        String cacheKey = "reverse:" + lat + "," + lng;
        CacheEntry cached = cache.get(cacheKey);
        if (cached != null && System.currentTimeMillis() - cached.timestamp < CACHE_TTL_MS) {
            return (Map<String, Object>) cached.data;
        }

        try {
            String location = lat + "," + lng;
            String urlStr = REVERSE_GEOCODING_URL + "?location=" + location
                    + "&output=json&ak=" + baiduAk + "&extensions_poi=0";
            JSONObject response = httpGet(urlStr);
            if (response == null || response.getInteger("status") != 0)
                return Collections.emptyMap();

            JSONObject result = response.getJSONObject("result");
            if (result == null)
                return Collections.emptyMap();

            Map<String, Object> item = new HashMap<>();
            item.put("latitude", lat);
            item.put("longitude", lng);
            item.put("address", result.getString("formatted_address"));
            item.put("province", result.getString("province"));
            item.put("city", result.getString("city"));
            item.put("district", result.getString("district"));

            cache.put(cacheKey, new CacheEntry(item));
            return item;
        } catch (Exception e) {
            log.error("逆地理编码失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    private JSONObject httpGet(String urlStr) {
        try {
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            if (code != 200)
                return null;

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null)
                    sb.append(line);
                return JSON.parseObject(sb.toString());
            }
        } catch (Exception e) {
            log.error("HTTP GET 失败: {}", e.getMessage());
            return null;
        }
    }

    private static class CacheEntry {
        Object data;
        long timestamp;

        CacheEntry(Object data) {
            this.data = data;
            this.timestamp = System.currentTimeMillis();
        }
    }
}
