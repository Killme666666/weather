package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.flink.entity.WeatherAlertRecord;
import un.com.backend.flink.entity.WeatherDataRecord;
import un.com.backend.service.DisasterRepository;
import un.com.backend.service.HBaseService;
import un.com.backend.service.RealtimeWeatherFetcherService;
import un.com.backend.service.UsgsEarthquakeService;
import un.com.backend.service.QWeatherService;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 统计分析 + Flink 实时数据展示 API
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class StatisticsController {

    private final DisasterRepository disasterRepository;
    private final UsgsEarthquakeService usgsService;
    private final QWeatherService qwService;
    private final HBaseService hbaseService;
    private final RealtimeWeatherFetcherService fetcherService;

    /** 今日总览 (优先HBase, fallback API) */
    @GetMapping("/statistics/overview")
    public Result<Map<String, Object>> getOverview() {
        Map<String, Object> overview = new LinkedHashMap<>();
        try {
            Map<String, Object> fromHbase = disasterRepository.getOverview();
            if (fromHbase != null && !fromHbase.isEmpty()) {
                return Result.success(fromHbase);
            }
        } catch (Exception e) {
            /* fallback */ }

        // Fallback: 实时API
        Map<String, Object> params = new HashMap<>();
        params.put("minmagnitude", 1.0);
        params.put("orderby", "time");
        params.put("limit", 100);
        List<Map<String, Object>> eqs = usgsService.queryEarthquakes(params);

        overview.put("todayEventCount", eqs.size());
        overview.put("todayEarthquakeCount", eqs.size());

        long redCount = eqs.stream().filter(e -> "RED".equals(e.get("severity"))).count();
        long orangeCount = eqs.stream().filter(e -> "ORANGE".equals(e.get("severity"))).count();
        long yellowCount = eqs.stream().filter(e -> "YELLOW".equals(e.get("severity"))).count();
        overview.put("redAlertCount", redCount);
        overview.put("orangeAlertCount", orangeCount);
        overview.put("yellowAlertCount", yellowCount);
        overview.put("blueAlertCount", eqs.stream().filter(e -> "BLUE".equals(e.get("severity"))).count());

        // 按震级范围统计
        Map<String, Long> magStats = new LinkedHashMap<>();
        magStats.put("M>=7.0", eqs.stream().filter(e -> getMag(e) >= 7.0).count());
        magStats.put("M6.0-6.9", eqs.stream().filter(e -> {
            Double m = getMag(e);
            return m >= 6.0 && m < 7.0;
        }).count());
        magStats.put("M4.0-5.9", eqs.stream().filter(e -> {
            Double m = getMag(e);
            return m >= 4.0 && m < 6.0;
        }).count());
        magStats.put("M<4.0", eqs.stream().filter(e -> {
            Double m = getMag(e);
            return m < 4.0;
        }).count());
        overview.put("magnitudeStats", magStats);

        // Flink 实时天气数据
        try {
            List<Map<String, Object>> typhoons = disasterRepository.queryTyphoons();
            overview.put("activeTyphoonCount", typhoons != null ? typhoons.size() : 0);
        } catch (Exception e) {
            overview.put("activeTyphoonCount", 0);
        }
        try {
            List<Map<String, Object>> warnings = disasterRepository.queryAlerts(null, null, "ACTIVE");
            overview.put("activeWarningCount", warnings != null ? warnings.size() : 0);
        } catch (Exception e) {
            overview.put("activeWarningCount", 0);
        }

        return Result.success(overview);
    }

    /** 趋势数据 */
    @GetMapping("/statistics/trend")
    public Result<List<Map<String, Object>>> getTrend(@RequestParam(defaultValue = "7") int days) {
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", java.time.LocalDate.now().minusDays(i).toString());
            item.put("eventCount", 0);
            item.put("alertCount", 0);
            trend.add(item);
        }
        return Result.success(trend);
    }

    /** Flink 实时天气数据 */
    @GetMapping("/statistics/realtime-weather")
    public Result<List<WeatherDataRecord>> getRealtimeWeather() {
        return Result.success(hbaseService.getRealtimeData());
    }

    /** Flink 告警记录 */
    @GetMapping("/statistics/flink-alerts")
    public Result<List<WeatherAlertRecord>> getFlinkAlerts(
            @RequestParam(defaultValue = "20") int limit) {
        return Result.success(hbaseService.getLatestAlerts(limit));
    }

    /** Flink 采集器状态 */
    @GetMapping("/statistics/collector-status")
    public Result<Map<String, Object>> getCollectorStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("weatherFetcherRunning", fetcherService.isRunning());
        status.put("testAlertMode", fetcherService.isTestAlertMode());
        status.put("hbaseReady", hbaseService.isHbaseReady());
        return Result.success(status);
    }

    @SuppressWarnings("unchecked")
    private Double getMag(Map<String, Object> e) {
        Map<String, Object> metrics = (Map<String, Object>) e.get("metrics");
        if (metrics == null)
            return null;
        Object mag = metrics.get("magnitude");
        return mag != null ? ((Number) mag).doubleValue() : 0.0;
    }
}
