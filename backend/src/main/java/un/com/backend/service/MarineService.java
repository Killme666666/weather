package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * 海洋预报服务
 * 调用 Open-Meteo Marine API 获取海洋数据
 */
@Slf4j
@Service
public class MarineService {

    private static final String MARINE_API = "https://marine-api.open-meteo.com/v1/marine";
    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 获取指定位置的海洋预报
     * 
     * @param latitude  纬度
     * @param longitude 经度
     * @return 海洋预报数据
     */
    public Map<String, Object> getMarineForecast(double latitude, double longitude) {
        try {
            String url = String.format(
                    "%s?latitude=%.4f&longitude=%.4f" +
                            "&current=wave_height,wave_direction,wave_period,wind_wave_height,swell_wave_height,swell_wave_period"
                            +
                            "&hourly=wave_height,wave_direction,wave_period,swell_wave_height" +
                            "&forecast_days=3&timezone=Asia/Shanghai",
                    MARINE_API, latitude, longitude);

            String response = restTemplate.getForObject(url, String.class);
            JSONObject json = JSON.parseObject(response);

            Map<String, Object> result = new HashMap<>();

            // 当前海洋数据
            JSONObject current = json.getJSONObject("current");
            if (current != null) {
                Map<String, Object> currentData = new HashMap<>();
                currentData.put("waveHeight", current.getDoubleValue("wave_height"));
                currentData.put("waveDirection", current.getDoubleValue("wave_direction"));
                currentData.put("wavePeriod", current.getDoubleValue("wave_period"));
                currentData.put("windWaveHeight", current.getDoubleValue("wind_wave_height"));
                currentData.put("swellWaveHeight", current.getDoubleValue("swell_wave_height"));
                currentData.put("swellWavePeriod", current.getDoubleValue("swell_wave_period"));
                currentData.put("time", current.getString("time"));
                result.put("current", currentData);
            }

            // 小时预报
            JSONObject hourly = json.getJSONObject("hourly");
            if (hourly != null) {
                Map<String, Object> hourlyData = new HashMap<>();
                hourlyData.put("time", hourly.getJSONArray("time"));
                hourlyData.put("waveHeight", hourly.getJSONArray("wave_height"));
                hourlyData.put("waveDirection", hourly.getJSONArray("wave_direction"));
                hourlyData.put("wavePeriod", hourly.getJSONArray("wave_period"));
                hourlyData.put("swellWaveHeight", hourly.getJSONArray("swell_wave_height"));
                result.put("hourly", hourlyData);
            }

            return result;
        } catch (Exception e) {
            log.error("获取海洋预报数据失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 获取浪高等级描述
     */
    public String getWaveHeightLevel(double height) {
        if (height < 0.5)
            return "平静";
        if (height < 1.25)
            return "轻浪";
        if (height < 2.5)
            return "中浪";
        if (height < 4.0)
            return "大浪";
        if (height < 6.0)
            return "巨浪";
        return "狂浪";
    }

    /**
     * 获取浪高对应颜色
     */
    public String getWaveHeightColor(double height) {
        if (height < 0.5)
            return "#52c41a";
        if (height < 1.25)
            return "#73d13d";
        if (height < 2.5)
            return "#faad14";
        if (height < 4.0)
            return "#ff7a45";
        if (height < 6.0)
            return "#f5222d";
        return "#cf1322";
    }
}
