package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.service.DisasterRepository;
import un.com.backend.service.UsgsEarthquakeService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 地震 API 控制器 - 完整对接 USGS FDSN / GeoServe / NSHMP / Seismic Design
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/earthquakes")
@RequiredArgsConstructor
public class EarthquakeController {

    private final DisasterRepository disasterRepository;
    private final UsgsEarthquakeService usgsService;

    // ==================== FDSN 地震查询 ====================

    /**
     * 地震事件查询 — 支持全套 FDSN 参数
     */
    @GetMapping("/query")
    public Result<List<Map<String, Object>>> query(
            @RequestParam(required = false) String starttime,
            @RequestParam(required = false) String endtime,
            @RequestParam(required = false) Double minmagnitude,
            @RequestParam(required = false) Double maxmagnitude,
            @RequestParam(required = false) Double mindepth,
            @RequestParam(required = false) Double maxdepth,
            @RequestParam(required = false) Double minlatitude,
            @RequestParam(required = false) Double maxlatitude,
            @RequestParam(required = false) Double minlongitude,
            @RequestParam(required = false) Double maxlongitude,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Double maxradiuskm,
            @RequestParam(required = false) String eventid,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) Integer offset,
            @RequestParam(required = false) String orderby,
            @RequestParam(required = false) String eventtype,
            @RequestParam(required = false) String alertlevel,
            @RequestParam(required = false) String reviewstatus,
            @RequestParam(required = false) String catalog,
            @RequestParam(required = false) String contributor) {

        Map<String, Object> params = new HashMap<>();
        if (starttime != null)
            params.put("starttime", starttime);
        if (endtime != null)
            params.put("endtime", endtime);
        if (minmagnitude != null)
            params.put("minmagnitude", minmagnitude);
        if (maxmagnitude != null)
            params.put("maxmagnitude", maxmagnitude);
        if (mindepth != null)
            params.put("mindepth", mindepth);
        if (maxdepth != null)
            params.put("maxdepth", maxdepth);
        if (minlatitude != null)
            params.put("minlatitude", minlatitude);
        if (maxlatitude != null)
            params.put("maxlatitude", maxlatitude);
        if (minlongitude != null)
            params.put("minlongitude", minlongitude);
        if (maxlongitude != null)
            params.put("maxlongitude", maxlongitude);
        if (latitude != null)
            params.put("latitude", latitude);
        if (longitude != null)
            params.put("longitude", longitude);
        if (maxradiuskm != null)
            params.put("maxradiuskm", maxradiuskm);
        if (eventid != null)
            params.put("eventid", eventid);
        if (limit != null)
            params.put("limit", limit);
        if (offset != null)
            params.put("offset", offset);
        if (orderby != null)
            params.put("orderby", orderby);
        if (eventtype != null)
            params.put("eventtype", eventtype);
        if (alertlevel != null)
            params.put("alertlevel", alertlevel);
        if (reviewstatus != null)
            params.put("reviewstatus", reviewstatus);
        if (catalog != null)
            params.put("catalog", catalog);
        if (contributor != null)
            params.put("contributor", contributor);

        return Result.success(usgsService.queryEarthquakes(params));
    }

    /** 地震事件统计 */
    @GetMapping("/count")
    public Result<Map<String, Object>> count(
            @RequestParam(required = false) String starttime,
            @RequestParam(required = false) String endtime,
            @RequestParam(required = false) Double minmagnitude,
            @RequestParam(required = false) Double maxmagnitude,
            @RequestParam(required = false) Double minlatitude,
            @RequestParam(required = false) Double maxlatitude,
            @RequestParam(required = false) Double minlongitude,
            @RequestParam(required = false) Double maxlongitude,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Double maxradiuskm) {

        Map<String, Object> params = new HashMap<>();
        if (starttime != null)
            params.put("starttime", starttime);
        if (endtime != null)
            params.put("endtime", endtime);
        if (minmagnitude != null)
            params.put("minmagnitude", minmagnitude);
        if (maxmagnitude != null)
            params.put("maxmagnitude", maxmagnitude);
        if (minlatitude != null)
            params.put("minlatitude", minlatitude);
        if (maxlatitude != null)
            params.put("maxlatitude", maxlatitude);
        if (minlongitude != null)
            params.put("minlongitude", minlongitude);
        if (maxlongitude != null)
            params.put("maxlongitude", maxlongitude);
        if (latitude != null)
            params.put("latitude", latitude);
        if (longitude != null)
            params.put("longitude", longitude);
        if (maxradiuskm != null)
            params.put("maxradiuskm", maxradiuskm);

        Map<String, Object> result = new HashMap<>();
        result.put("count", usgsService.countEarthquakes(params));
        return Result.success(result);
    }

    /** 获取地震事件详情 */
    @GetMapping("/{eventId}")
    public Result<Map<String, Object>> getDetail(@PathVariable String eventId) {
        try {
            Map<String, Object> fromHbase = disasterRepository.getEventById(eventId);
            if (fromHbase != null)
                return Result.success(fromHbase);
        } catch (Exception e) {
            /* fall through */
        }
        Map<String, Object> params = new HashMap<>();
        params.put("eventid", eventId);
        List<Map<String, Object>> all = usgsService.queryEarthquakes(params);
        return all.stream()
                .findFirst()
                .map(Result::success)
                .orElse(Result.error(404, "地震事件不存在"));
    }

    // ==================== 兼容旧接口 ====================

    /** @deprecated 使用 /query 替代，支持更多参数 */
    @GetMapping("/realtime")
    public Result<List<Map<String, Object>>> getRealtime(
            @RequestParam(required = false) Double minMagnitude) {
        try {
            List<Map<String, Object>> fromHbase = disasterRepository.queryEarthquakes(minMagnitude);
            if (fromHbase != null && !fromHbase.isEmpty())
                return Result.success(fromHbase);
        } catch (Exception e) {
            log.warn("[Earthquake] HBase 读取失败，回退到 USGS: {}", e.getMessage());
        }
        Map<String, Object> params = new HashMap<>();
        params.put("minmagnitude", minMagnitude != null ? minMagnitude : 4.0);
        params.put("orderby", "time");
        return Result.success(usgsService.queryEarthquakes(params));
    }

    // ==================== FDSN 元数据 ====================

    @GetMapping("/catalogs")
    public Result<List<String>> getCatalogs() {
        return Result.success(usgsService.getCatalogs());
    }

    @GetMapping("/contributors")
    public Result<List<String>> getContributors() {
        return Result.success(usgsService.getContributors());
    }

    @GetMapping("/metadata")
    public Result<Map<String, Object>> getMetadata() {
        return Result.success(usgsService.getMetadata());
    }

    // ==================== GeoServe ====================

    @GetMapping("/geoserve/places")
    public Result<List<Map<String, Object>>> geoservePlaces(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(defaultValue = "100") int maxradiuskm,
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(defaultValue = "geonames") String type) {
        return Result.success(usgsService.geoservePlaces(latitude, longitude, maxradiuskm, limit, type));
    }

    @GetMapping("/geoserve/regions")
    public Result<Map<String, Object>> geoserveRegions(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(defaultValue = "fe") String type,
            @RequestParam(defaultValue = "false") boolean includeGeometry) {
        return Result.success(usgsService.geoserveRegions(latitude, longitude, type, includeGeometry));
    }

    @GetMapping("/geoserve/layers")
    public Result<Map<String, Object>> geoserveLayers(
            @RequestParam(defaultValue = "fe") String type) {
        return Result.success(usgsService.geoserveLayers(type));
    }

    // ==================== NSHMP 地震危害 ====================

    @GetMapping("/hazard")
    public Result<Map<String, Object>> hazard(
            @RequestParam(defaultValue = "E2014") String edition,
            @RequestParam(defaultValue = "WUS") String region,
            @RequestParam double longitude,
            @RequestParam double latitude,
            @RequestParam(defaultValue = "PGA") String imt,
            @RequestParam(defaultValue = "760") int vs30) {
        return Result.success(usgsService.nshmpHazard(edition, region, longitude, latitude, imt, vs30));
    }

    @GetMapping("/deagg")
    public Result<Map<String, Object>> deagg(
            @RequestParam(defaultValue = "E2014") String edition,
            @RequestParam(defaultValue = "WUS") String region,
            @RequestParam double longitude,
            @RequestParam double latitude,
            @RequestParam(defaultValue = "PGA") String imt,
            @RequestParam(defaultValue = "760") int vs30,
            @RequestParam(defaultValue = "2475") int returnPeriod) {
        return Result.success(usgsService.nshmpDeagg(edition, region, longitude, latitude, imt, vs30, returnPeriod));
    }

    @GetMapping("/rate")
    public Result<Map<String, Object>> rate(
            @RequestParam(defaultValue = "E2014") String edition,
            @RequestParam(defaultValue = "WUS") String region,
            @RequestParam double longitude,
            @RequestParam double latitude,
            @RequestParam(defaultValue = "20") double distance) {
        return Result.success(usgsService.nshmpRate(edition, region, longitude, latitude, distance));
    }

    @GetMapping("/probability")
    public Result<Map<String, Object>> probability(
            @RequestParam(defaultValue = "E2014") String edition,
            @RequestParam(defaultValue = "WUS") String region,
            @RequestParam double longitude,
            @RequestParam double latitude,
            @RequestParam(defaultValue = "20") double distance,
            @RequestParam(defaultValue = "50") int timespan) {
        return Result.success(usgsService.nshmpProbability(edition, region, longitude, latitude, distance, timespan));
    }

    @GetMapping("/gmm/spectra")
    public Result<Map<String, Object>> gmmSpectra(
            @RequestParam String gmm,
            @RequestParam double mw,
            @RequestParam double rjb,
            @RequestParam double rrup,
            @RequestParam double rx,
            @RequestParam(defaultValue = "760") int vs30,
            @RequestParam(required = false) String imt) {
        return Result.success(usgsService.nshmpGmmSpectra(gmm, mw, rjb, rrup, rx, vs30, imt));
    }

    // ==================== Seismic Design ====================

    @GetMapping("/design/{code}")
    public Result<Map<String, Object>> seismicDesign(
            @PathVariable String code,
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(required = false) String siteClass,
            @RequestParam(required = false) String riskCategory,
            @RequestParam(required = false) String tal) {
        return Result.success(usgsService.seismicDesign(code, latitude, longitude, siteClass, riskCategory, tal));
    }
}
