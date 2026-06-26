package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.service.DisasterDataService;
import un.com.backend.service.DisasterRepository;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 预警 API 控制器
 * 数据来源: HBase (primary, Flink 写入) → 和风天气 API (fallback)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final DisasterRepository disasterRepository;
    private final DisasterDataService dataService;

    @GetMapping("/active")
    public Result<List<Map<String, Object>>> getActive(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String region) {
        try {
            List<Map<String, Object>> fromHbase = disasterRepository.queryAlerts(category, severity, "ACTIVE");
            if (fromHbase != null && !fromHbase.isEmpty()) {
                if (region != null && !region.isEmpty()) {
                    fromHbase = fromHbase.stream()
                            .filter(a -> {
                                Map<String, Object> loc = (Map<String, Object>) a.get("location");
                                return loc != null && loc.get("name") != null
                                        && ((String) loc.get("name")).contains(region);
                            }).collect(Collectors.toList());
                }
                return Result.success(fromHbase);
            }
        } catch (Exception e) {
            log.warn("[Alert] HBase 读取失败，回退到和风直接查询: {}", e.getMessage());
        }
        return Result.success(dataService.fetchWarnings(category, severity));
    }

    @GetMapping("/{alertId}")
    public Result<Map<String, Object>> getDetail(@PathVariable String alertId) {
        try {
            Map<String, Object> fromHbase = disasterRepository.getAlertById(alertId);
            if (fromHbase != null)
                return Result.success(fromHbase);
        } catch (Exception e) {
            /* fall through */ }
        return Result.error(404, "预警不存在");
    }

    @PostMapping("/{alertId}/acknowledge")
    public Result<Void> acknowledge(@PathVariable String alertId) {
        return Result.success();
    }

    @GetMapping("/history")
    public Result<List<Map<String, Object>>> getHistory(
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        try {
            List<Map<String, Object>> fromHbase = disasterRepository.queryAlerts(null, null, null);
            if (fromHbase != null && !fromHbase.isEmpty()) {
                int from = (page - 1) * size;
                if (from >= fromHbase.size())
                    return Result.success(Collections.emptyList());
                int to = Math.min(from + size, fromHbase.size());
                return Result.success(fromHbase.subList(from, to));
            }
        } catch (Exception e) {
            log.warn("[Alert] HBase 历史查询失败: {}", e.getMessage());
        }
        return Result.success(Collections.emptyList());
    }
}
