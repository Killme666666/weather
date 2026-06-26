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
 * 台风 API 控制器
 * 数据来源: HBase (primary, Flink 写入) → 和风天气 API (fallback)
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/typhoons")
@RequiredArgsConstructor
public class TyphoonController {

    private final DisasterRepository disasterRepository;
    private final DisasterDataService dataService;

    @GetMapping("/active")
    public Result<List<Map<String, Object>>> getActive() {
        try {
            List<Map<String, Object>> fromHbase = disasterRepository.queryTyphoons();
            if (fromHbase != null && !fromHbase.isEmpty()) {
                return Result.success(fromHbase);
            }
        } catch (Exception e) {
            log.warn("[Typhoon] HBase 读取失败，回退到和风直接查询: {}", e.getMessage());
        }
        return Result.success(dataService.fetchActiveTyphoons());
    }

    @GetMapping("/{typhoonId}/track")
    public Result<List<Map<String, Object>>> getTrack(
            @PathVariable String typhoonId,
            @RequestParam(defaultValue = "false") boolean includeForecast) {
        try {
            List<Map<String, Object>> fromHbase = disasterRepository.queryTyphoonTrack(typhoonId);
            if (fromHbase != null && !fromHbase.isEmpty()) {
                return Result.success(fromHbase);
            }
        } catch (Exception e) {
            log.warn("[Typhoon] HBase 路径查询失败，回退到和风直接查询: {}", e.getMessage());
        }
        return Result.success(dataService.fetchTyphoonTrack(typhoonId, includeForecast));
    }
}
