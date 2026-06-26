package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * 空气质量服务
 * 调用 Open-Meteo Air Quality API 获取空气质量数据
 */
@Slf4j
@Service
public class AirQualityService {

    private static final String AIR_QUALITY_API = "https://air-quality-api.open-meteo.com/v1/air-quality";
    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 获取指定城市的空气质量数据
     * 
     * @param latitude  纬度
     * @param longitude 经度
     * @return 空气质量数据
     */
    public Map<String, Object> getAirQuality(double latitude, double longitude) {
        try {
            String url = String.format(
                    "%s?latitude=%.4f&longitude=%.4f" +
                            "&current=us_aqi,pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone" +
                            "&timezone=Asia/Shanghai",
                    AIR_QUALITY_API, latitude, longitude);

            String response = restTemplate.getForObject(url, String.class);
            JSONObject json = JSON.parseObject(response);

            Map<String, Object> result = new HashMap<>();
            JSONObject current = json.getJSONObject("current");

            if (current != null) {
                result.put("aqi", current.getIntValue("us_aqi"));
                result.put("pm25", current.getDoubleValue("pm2_5"));
                result.put("pm10", current.getDoubleValue("pm10"));
                result.put("co", current.getDoubleValue("carbon_monoxide"));
                result.put("no2", current.getDoubleValue("nitrogen_dioxide"));
                result.put("so2", current.getDoubleValue("sulphur_dioxide"));
                result.put("o3", current.getDoubleValue("ozone"));
                result.put("time", current.getString("time"));

                // AQI 等级描述
                result.put("level", getAQILevel(current.getIntValue("us_aqi")));
                result.put("color", getAQIColor(current.getIntValue("us_aqi")));
            }

            return result;
        } catch (Exception e) {
            log.error("获取空气质量数据失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 获取多个城市的空气质量
     */
    public List<Map<String, Object>> getMultiCityAirQuality(List<double[]> locations) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (double[] loc : locations) {
            Map<String, Object> aq = getAirQuality(loc[0], loc[1]);
            if (!aq.isEmpty()) {
                results.add(aq);
            }
        }
        return results;
    }

    /**
     * 获取 AQI 等级描述
     */
    private String getAQILevel(int aqi) {
        if (aqi <= 50)
            return "优";
        if (aqi <= 100)
            return "良";
        if (aqi <= 150)
            return "轻度污染";
        if (aqi <= 200)
            return "中度污染";
        if (aqi <= 300)
            return "重度污染";
        return "严重污染";
    }

    /**
     * 获取 AQI 对应颜色
     */
    private String getAQIColor(int aqi) {
        if (aqi <= 50)
            return "#52c41a";
        if (aqi <= 100)
            return "#faad14";
        if (aqi <= 150)
            return "#fa8c16";
        if (aqi <= 200)
            return "#f5222d";
        if (aqi <= 300)
            return "#cf1322";
        return "#800000";
    }
}
