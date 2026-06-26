package un.com.backend.controller;

import com.alibaba.fastjson.JSONObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.service.QWeatherService;

/**
 * 和风天气完整 API 控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/weather")
@RequiredArgsConstructor
public class QWeatherController {

    private final QWeatherService qw;

    // ==================== Geo ====================

    @GetMapping("/geo/city")
    public Result<JSONObject> cityLookup(
            @RequestParam String location,
            @RequestParam(required = false) String adm,
            @RequestParam(required = false) String range,
            @RequestParam(required = false) Integer number) {
        JSONObject ret = qw.cityLookup(location, adm, range, number);
        return ret != null ? Result.success(ret) : Result.error("查询失败");
    }

    @GetMapping("/geo/top")
    public Result<JSONObject> topCities(
            @RequestParam(defaultValue = "cn") String range,
            @RequestParam(defaultValue = "10") Integer number) {
        JSONObject ret = qw.topCities(range, number);
        return ret != null ? Result.success(ret) : Result.error("查询失败");
    }

    @GetMapping("/geo/poi")
    public Result<JSONObject> poiLookup(
            @RequestParam String location, @RequestParam String type,
            @RequestParam(required = false) String city, @RequestParam(required = false) Integer number) {
        return Result.success(qw.poiLookup(location, type, city, number));
    }

    // ==================== 天气 ====================

    @GetMapping("/now")
    public Result<JSONObject> weatherNow(@RequestParam String location) {
        JSONObject ret = qw.weatherNow(location);
        return ret != null ? Result.success(ret) : Result.error("查询失败");
    }

    @GetMapping("/daily")
    public Result<JSONObject> weatherDaily(
            @RequestParam String location, @RequestParam(defaultValue = "7d") String days) {
        return Result.success(qw.weatherDaily(location, days));
    }

    @GetMapping("/hourly")
    public Result<JSONObject> weatherHourly(
            @RequestParam String location, @RequestParam(defaultValue = "24h") String hours) {
        return Result.success(qw.weatherHourly(location, hours));
    }

    @GetMapping("/grid/now")
    public Result<JSONObject> gridWeatherNow(@RequestParam String location) {
        return Result.success(qw.gridWeatherNow(location));
    }

    @GetMapping("/grid/daily")
    public Result<JSONObject> gridWeatherDaily(
            @RequestParam String location, @RequestParam(defaultValue = "3d") String days) {
        return Result.success(qw.gridWeatherDaily(location, days));
    }

    @GetMapping("/grid/hourly")
    public Result<JSONObject> gridWeatherHourly(
            @RequestParam String location, @RequestParam(defaultValue = "24h") String hours) {
        return Result.success(qw.gridWeatherHourly(location, hours));
    }

    @GetMapping("/minutely")
    public Result<JSONObject> minutelyPrecip(@RequestParam String location) {
        return Result.success(qw.minutelyPrecip(location));
    }

    @GetMapping("/alert")
    public Result<JSONObject> weatherAlert(
            @RequestParam double lat, @RequestParam double lng) {
        return Result.success(qw.weatherAlert(lat, lng));
    }

    @GetMapping("/indices")
    public Result<JSONObject> weatherIndices(
            @RequestParam String location, @RequestParam(defaultValue = "1d") String days,
            @RequestParam(required = false) String type) {
        return Result.success(qw.weatherIndices(location, days, type));
    }

    // ==================== 空气质量 ====================

    @GetMapping("/aqi/current")
    public Result<JSONObject> airCurrent(@RequestParam double lat, @RequestParam double lng) {
        return Result.success(qw.airCurrent(lat, lng));
    }

    @GetMapping("/aqi/hourly")
    public Result<JSONObject> airHourly(@RequestParam double lat, @RequestParam double lng) {
        return Result.success(qw.airHourly(lat, lng));
    }

    @GetMapping("/aqi/daily")
    public Result<JSONObject> airDaily(@RequestParam double lat, @RequestParam double lng) {
        return Result.success(qw.airDaily(lat, lng));
    }

    @GetMapping("/aqi/station")
    public Result<JSONObject> airStation(@RequestParam String locationId) {
        return Result.success(qw.airStation(locationId));
    }

    // ==================== 历史 ====================

    @GetMapping("/historical/weather")
    public Result<JSONObject> historicalWeather(
            @RequestParam String location, @RequestParam String date) {
        return Result.success(qw.historicalWeather(location, date));
    }

    @GetMapping("/historical/air")
    public Result<JSONObject> historicalAir(
            @RequestParam String location, @RequestParam String date) {
        return Result.success(qw.historicalAir(location, date));
    }

    // ==================== 天文 ====================

    @GetMapping("/astronomy/sun")
    public Result<JSONObject> sun(@RequestParam String location, @RequestParam String date) {
        return Result.success(qw.sun(location, date));
    }

    @GetMapping("/astronomy/moon")
    public Result<JSONObject> moon(@RequestParam String location, @RequestParam String date) {
        return Result.success(qw.moon(location, date));
    }

    @GetMapping("/astronomy/solar-elevation")
    public Result<JSONObject> solarElevation(
            @RequestParam String location, @RequestParam String date, @RequestParam String time,
            @RequestParam(required = false) String tz, @RequestParam(required = false) String alt) {
        return Result.success(qw.solarElevation(location, date, time, tz, alt));
    }
}
