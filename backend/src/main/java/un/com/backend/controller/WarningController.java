package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.service.DisasterDataService;
import un.com.backend.service.DisasterRepository;

import java.util.List;
import java.util.Map;

/**
 * 气象预警 API 控制器
 * 数据来源: HBase (primary, Flink 写入) → 和风天气 API (fallback)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/warnings")
@RequiredArgsConstructor
public class WarningController {

    private final DisasterRepository disasterRepository;
    private final DisasterDataService dataService;

    @GetMapping("/active")
    public Result<List<Map<String, Object>>> getActive(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String severity) {
        try {
            List<Map<String, Object>> fromHbase = disasterRepository.queryAlerts(type, severity, "ACTIVE");
            if (fromHbase != null && !fromHbase.isEmpty()) {
                // 过滤掉非气象预警（排除地震/台风类别）
                fromHbase.removeIf(a -> {
                    String cat = (String) a.get("disasterCategory");
                    return "EARTHQUAKE".equals(cat) || "TYPHOON".equals(cat);
                });
                return Result.success(fromHbase);
            }
        } catch (Exception e) {
            log.warn("[Warning] HBase 读取失败，回退到和风直接查询: {}", e.getMessage());
        }
        return Result.success(dataService.fetchWarnings(type, severity));
    }
}
