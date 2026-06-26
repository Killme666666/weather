package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 历史天气服务
 * 调用 Open-Meteo Historical API 获取历史天气数据
 */
@Slf4j
@Service
public class HistoricalWeatherService {

    private static final String HISTORICAL_API = "https://archive-api.open-meteo.com/v1/archive";
    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 获取历史同期天气数据
     * 
     * @param latitude  纬度
     * @param longitude 经度
     * @param daysAgo   天数（向前推几天）
     * @return 历史天气数据
     */
    public Map<String, Object> getHistoricalWeather(double latitude, double longitude, int daysAgo) {
        LocalDate endDate = LocalDate.now().minusDays(daysAgo);
        LocalDate startDate = endDate.minusDays(6); // 获取一周数据

        return getHistoricalWeatherByDateRange(latitude, longitude, startDate, endDate);
    }

    /**
     * 获取指定日期范围的历史天气
     */
    public Map<String, Object> getHistoricalWeatherByDateRange(double latitude, double longitude,
            LocalDate startDate, LocalDate endDate) {
        try {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
            String url = String.format(
                    "%s?latitude=%.4f&longitude=%.4f" +
                            "&start_date=%s&end_date=%s" +
                            "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,windspeed_10m_max" +
                            "&timezone=Asia/Shanghai",
                    HISTORICAL_API, latitude, longitude,
                    startDate.format(fmt), endDate.format(fmt));

            String response = restTemplate.getForObject(url, String.class);
            JSONObject json = JSON.parseObject(response);

            Map<String, Object> result = new HashMap<>();
            JSONObject daily = json.getJSONObject("daily");

            if (daily != null) {
                result.put("dates", daily.getJSONArray("time"));
                result.put("tempMax", daily.getJSONArray("temperature_2m_max"));
                result.put("tempMin", daily.getJSONArray("temperature_2m_min"));
                result.put("precipitation", daily.getJSONArray("precipitation_sum"));
                result.put("windMax", daily.getJSONArray("windspeed_10m_max"));
            }

            result.put("startDate", startDate.toString());
            result.put("endDate", endDate.toString());

            return result;
        } catch (Exception e) {
            log.error("获取历史天气数据失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 获取去年同期数据对比
     */
    public Map<String, Object> getYearOverYearComparison(double latitude, double longitude) {
        LocalDate today = LocalDate.now();
        LocalDate lastYear = today.minusYears(1);

        Map<String, Object> thisYear = getHistoricalWeatherByDateRange(latitude, longitude,
                today.minusDays(7), today);
        Map<String, Object> lastYearData = getHistoricalWeatherByDateRange(latitude, longitude,
                lastYear.minusDays(7), lastYear);

        Map<String, Object> comparison = new HashMap<>();
        comparison.put("current", thisYear);
        comparison.put("lastYear", lastYearData);

        return comparison;
    }

    /**
     * 计算历史平均值
     */
    public Map<String, Object> getHistoricalAverage(double latitude, double longitude, int years) {
        LocalDate today = LocalDate.now();
        List<Double> avgTemps = new ArrayList<>();
        List<Double> avgPrecip = new ArrayList<>();

        for (int i = 1; i <= years; i++) {
            LocalDate yearDate = today.minusYears(i);
            Map<String, Object> data = getHistoricalWeatherByDateRange(latitude, longitude,
                    yearDate.minusDays(3), yearDate.plusDays(3));

            JSONArray tempMax = (JSONArray) data.get("tempMax");
            JSONArray tempMin = (JSONArray) data.get("tempMin");

            if (tempMax != null && tempMin != null) {
                double sum = 0;
                int count = 0;
                for (int j = 0; j < tempMax.size(); j++) {
                    if (tempMax.get(j) != null && tempMin.get(j) != null) {
                        sum += (tempMax.getDouble(j) + tempMin.getDouble(j)) / 2;
                        count++;
                    }
                }
                if (count > 0)
                    avgTemps.add(sum / count);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("averageTemperatures", avgTemps);
        result.put("years", years);

        return result;
    }
}
