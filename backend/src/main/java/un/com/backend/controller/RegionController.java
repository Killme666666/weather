package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.entity.User;
import un.com.backend.repository.AlertSubscriptionRepository;
import un.com.backend.repository.UserRepository;
import un.com.backend.security.JwtProvider;
import un.com.backend.service.RegionService;

import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 监控区域管理 API 控制器 - JSON文件持久化，用户隔离
 */
@RestController
@RequestMapping("/api/v1/regions")
@RequiredArgsConstructor
public class RegionController {

    private final JwtProvider jwtProvider;
    private final UserRepository userRepository;
    private final RegionService regionService;
    private final AlertSubscriptionRepository subscriptionRepository;

    private Long getCurrentUserId(HttpServletRequest request) {
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
            String email = jwtProvider.getEmailFromToken(token);
            if (email != null) {
                User user = userRepository.findByEmail(email).orElse(null);
                if (user != null)
                    return user.getId();
            }
        }
        return null;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> getAll(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (userId == null)
            return Result.error(401, "未登录");
        // 只返回当前用户的区域
        return Result.success(regionService.getUserRegions(userId));
    }

    @PostMapping
    public Result<Void> add(@RequestBody Map<String, Object> region, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (userId == null)
            return Result.error(401, "未登录");
        region.put("userId", userId);
        regionService.addRegion(region);
        return Result.success();
    }

    @DeleteMapping("/{regionId}")
    public Result<Void> delete(@PathVariable String regionId, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (userId == null)
            return Result.error(401, "未登录");
        // 只能删除自己的区域
        boolean removed = regionService.deleteRegion(regionId, userId);
        if (removed) {
            return Result.success();
        }
        return Result.error("区域不存在或无权删除");
    }

    @PostMapping("/reorder")
    public Result<Void> reorder(@RequestBody List<Map<String, Object>> orderData, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (userId == null)
            return Result.error(401, "未登录");
        // 只重排当前用户的区域
        regionService.reorderRegions(orderData, userId);
        return Result.success();
    }
}
