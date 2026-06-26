package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.service.DisasterDataService;
import un.com.backend.service.GeoService;

import java.util.Map;

/**
 * 地理编码 API 控制器
 */
@RestController
@RequestMapping("/api/v1/geo")
@RequiredArgsConstructor
public class GeoController {

    private final DisasterDataService dataService;

    /** 正向地理编码：关键词搜索地点 */
    @GetMapping("/search")
    public Result<Map<String, Object>> search(@RequestParam String keyword) {
        Map<String, Object> result = dataService.searchLocation(keyword);
        if (result == null)
            return Result.error("未找到该地点");
        return Result.success(result);
    }

    /** 逆地理编码：经纬度转地址（仍用 GeoService 缓存） */
    @GetMapping("/reverse")
    public Result<Map<String, Object>> reverse(
            @RequestParam double lat,
            @RequestParam double lng) {
        return Result.success(dataService.searchLocation(lat + "," + lng));
    }
}
