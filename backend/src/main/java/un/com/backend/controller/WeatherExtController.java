package un.com.backend.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import un.com.backend.service.AirQualityService;
import un.com.backend.service.MarineService;
import un.com.backend.service.HistoricalWeatherService;

import java.time.LocalDate;
import java.util.*;

/**
 * 扩展天气 API 控制器
 * 提供空气质量、海洋预报、历史对比等扩展功能
 */
@RestController
@RequestMapping("/api/weather/ext")
public class WeatherExtController {

    @Autowired
    private AirQualityService airQualityService;

    @Autowired
    private MarineService marineService;

    @Autowired
    private HistoricalWeatherService historicalWeatherService;

    /**
     * 获取空气质量数据
     * GET /api/weather/ext/air-quality?lat=39.9&lon=116.4
     */
    @GetMapping("/air-quality")
    public ResponseEntity<Map<String, Object>> getAirQuality(
            @RequestParam("lat") double latitude,
            @RequestParam("lon") double longitude) {
        Map<String, Object> result = airQualityService.getAirQuality(latitude, longitude);
        if (result.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "获取空气质量数据失败"));
        }
        return ResponseEntity.ok(result);
    }

    /**
     * 获取多个城市空气质量
     * POST /api/weather/ext/air-quality/batch
     * Body: [[39.9, 116.4], [31.2, 121.5], ...]
     */
    @PostMapping("/air-quality/batch")
    public ResponseEntity<List<Map<String, Object>>> getBatchAirQuality(
            @RequestBody List<double[]> locations) {
        List<Map<String, Object>> results = airQualityService.getMultiCityAirQuality(locations);
        return ResponseEntity.ok(results);
    }

    /**
     * 获取海洋预报数据
     * GET /api/weather/ext/marine?lat=39.9&lon=116.4
     */
    @GetMapping("/marine")
    public ResponseEntity<Map<String, Object>> getMarineForecast(
            @RequestParam("lat") double latitude,
            @RequestParam("lon") double longitude) {
        Map<String, Object> result = marineService.getMarineForecast(latitude, longitude);
        if (result.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "获取海洋预报数据失败"));
        }
        return ResponseEntity.ok(result);
    }

    /**
     * 获取历史天气数据
     * GET /api/weather/ext/historical?lat=39.9&lon=116.4&daysAgo=365
     */
    @GetMapping("/historical")
    public ResponseEntity<Map<String, Object>> getHistoricalWeather(
            @RequestParam("lat") double latitude,
            @RequestParam("lon") double longitude,
            @RequestParam(value = "daysAgo", defaultValue = "365") int daysAgo) {
        Map<String, Object> result = historicalWeatherService.getHistoricalWeather(latitude, longitude, daysAgo);
        if (result.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "获取历史天气数据失败"));
        }
        return ResponseEntity.ok(result);
    }

    /**
     * 获取去年同期对比数据
     * GET /api/weather/ext/historical/yoy?lat=39.9&lon=116.4
     */
    @GetMapping("/historical/yoy")
    public ResponseEntity<Map<String, Object>> getYearOverYearComparison(
            @RequestParam("lat") double latitude,
            @RequestParam("lon") double longitude) {
        Map<String, Object> result = historicalWeatherService.getYearOverYearComparison(latitude, longitude);
        return ResponseEntity.ok(result);
    }

    /**
     * 获取指定日期范围的历史天气
     * GET
     * /api/weather/ext/historical/range?lat=39.9&lon=116.4&start=2024-01-01&end=2024-01-07
     */
    @GetMapping("/historical/range")
    public ResponseEntity<Map<String, Object>> getHistoricalWeatherByRange(
            @RequestParam("lat") double latitude,
            @RequestParam("lon") double longitude,
            @RequestParam("start") String startDate,
            @RequestParam("end") String endDate) {
        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);
        Map<String, Object> result = historicalWeatherService.getHistoricalWeatherByDateRange(
                latitude, longitude, start, end);
        return ResponseEntity.ok(result);
    }
}
