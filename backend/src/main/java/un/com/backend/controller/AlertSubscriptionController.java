package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.entity.User;
import un.com.backend.entity.UserAlertSubscription;
import un.com.backend.repository.AlertSubscriptionRepository;
import un.com.backend.repository.UserRepository;
import un.com.backend.security.JwtProvider;
import un.com.backend.service.RegionService;

import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.Optional;

@Slf4j
@RestController
@RequestMapping("/api/v1/alert-subscriptions")
@RequiredArgsConstructor
public class AlertSubscriptionController {

    private final AlertSubscriptionRepository subRepo;
    private final UserRepository userRepository;
    private final JwtProvider jwtProvider;
    private final RegionService regionService;

    /** 获取当前用户的所有订阅 */
    @GetMapping
    public Result<List<UserAlertSubscription>> list(HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        // 返回所有订阅（含禁用的，前端需要显示）
        return Result.success(subRepo.findByUserId(user.getId()));
    }

    /** 创建订阅 */
    @PostMapping
    public Result<UserAlertSubscription> create(@RequestBody UserAlertSubscription sub,
            HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        sub.setId(null);
        sub.setUserId(user.getId());
        sub.setEnabled(true);
        return Result.success(subRepo.save(sub));
    }

    /** 更新订阅 */
    @PutMapping("/{id}")
    public Result<UserAlertSubscription> update(@PathVariable Long id,
            @RequestBody UserAlertSubscription sub,
            HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        UserAlertSubscription existing = subRepo.findById(id).orElse(null);
        if (existing == null || !existing.getUserId().equals(user.getId()))
            return Result.error(404, "订阅不存在");
        existing.setName(sub.getName());
        existing.setAlertType(sub.getAlertType());
        existing.setRegionId(sub.getRegionId());
        existing.setCityName(sub.getCityName());
        existing.setProvince(sub.getProvince());
        existing.setAdm2(sub.getAdm2());
        existing.setLatitude(sub.getLatitude());
        existing.setLongitude(sub.getLongitude());
        existing.setRadiusKm(sub.getRadiusKm());
        existing.setMagnitudeThreshold(sub.getMagnitudeThreshold());
        existing.setWindThreshold(sub.getWindThreshold());
        existing.setSeverityThreshold(sub.getSeverityThreshold());
        existing.setEnabled(sub.getEnabled());
        existing.setEmailNotify(sub.getEmailNotify());
        return Result.success(subRepo.save(existing));
    }

    /** 删除订阅 */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id, HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        UserAlertSubscription sub = subRepo.findById(id).orElse(null);
        if (sub == null || !sub.getUserId().equals(user.getId()))
            return Result.error(404, "订阅不存在");
        log.info("[Delete] 删除订阅: id={}, userId={}, name={}", id, sub.getUserId(), sub.getName());
        subRepo.delete(sub);
        log.info("[Delete] 订阅 {} 已删除", id);
        return Result.success("已删除");
    }

    /**
     * 批量创建订阅（管理员专用）
     * 为多个用户批量创建相同配置的订阅，同时创建区域
     */
    @PostMapping("/batch")
    public Result<?> batchCreate(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        User operator = getCurrentUser(request);
        if (operator == null || !operator.isAdmin())
            return Result.error(403, "需要管理员权限");

        @SuppressWarnings("unchecked")
        List<Number> userIds = (List<Number>) body.get("userIds");
        if (userIds == null || userIds.isEmpty())
            return Result.error("请选择用户");

        String name = (String) body.getOrDefault("name", "");
        String alertType = (String) body.getOrDefault("alertType", "WEATHER_ALERT");
        String severityThreshold = (String) body.getOrDefault("severityThreshold", "ORANGE");
        Boolean emailNotify = (Boolean) body.getOrDefault("emailNotify", true);
        String cityName = (String) body.getOrDefault("cityName", "");
        String province = (String) body.get("province");
        String adm2 = (String) body.get("adm2");
        Double latitude = body.get("latitude") != null ? ((Number) body.get("latitude")).doubleValue() : null;
        Double longitude = body.get("longitude") != null ? ((Number) body.get("longitude")).doubleValue() : null;

        if (latitude == null || longitude == null)
            return Result.error("请选择有效的监测区域");

        int created = 0;
        List<Map<String, Object>> details = new ArrayList<>();
        for (Number userIdNum : userIds) {
            Long userId = userIdNum.longValue();
            // 检查用户是否存在
            User targetUser = userRepository.findById(userId).orElse(null);
            if (targetUser == null) {
                log.warn("[Batch] 用户ID不存在: {}", userId);
                continue;
            }

            // 检查用户是否已有该区域，如果没有则创建
            String regionId = regionService.findOrCreateRegion(userId, cityName, province, adm2, latitude, longitude);

            // 去重：如果该用户已有相同区域+相同监测类型的订阅，跳过
            Optional<UserAlertSubscription> existingSub = subRepo.findByUserIdAndRegionIdAndAlertType(userId, regionId, alertType);
            if (existingSub.isPresent()) {
                log.info("[Batch] 用户 {} 已有区域 {} + 类型 {} 的订阅(id:{})，跳过", userId, regionId, alertType, existingSub.get().getId());
                continue;
            }

            UserAlertSubscription sub = UserAlertSubscription.builder()
                    .userId(userId)
                    .regionId(regionId) // 设置区域ID
                    .name(name.isEmpty() ? cityName + "预警监测" : name)
                    .alertType(alertType)
                    .cityName(cityName)
                    .province(province)
                    .adm2(adm2)
                    .latitude(latitude)
                    .longitude(longitude)
                    .radiusKm(50.0) // 默认50km
                    .severityThreshold(severityThreshold)
                    .enabled(true)
                    .emailNotify(emailNotify)
                    .build();
            subRepo.save(sub);
            created++;

            Map<String, Object> detail = new HashMap<>();
            detail.put("userId", userId);
            detail.put("email", targetUser.getEmail());
            detail.put("username", targetUser.getUsername());
            detail.put("regionId", regionId);
            details.add(detail);

            log.info("[Batch] 已为用户 {} ({}) 创建订阅: {} - {} (regionId: {})",
                    targetUser.getEmail(), userId, cityName, alertType, regionId);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("created", created);
        result.put("details", details);
        return Result.success(result);
    }

    /**
     * 获取所有订阅（管理员专用）
     * 用于查看批量配置结果
     */
    @GetMapping("/admin/all")
    public Result<?> getAllSubscriptions(HttpServletRequest request) {
        User operator = getCurrentUser(request);
        if (operator == null || !operator.isAdmin())
            return Result.error(403, "需要管理员权限");

        // 只返回启用的订阅
        List<UserAlertSubscription> allSubs = subRepo.findByEnabledTrue();
        log.info("[AdminAll] 查询到 {} 个启用的订阅", allSubs.size());

        List<Map<String, Object>> result = new ArrayList<>();

        for (UserAlertSubscription sub : allSubs) {
            User user = userRepository.findById(sub.getUserId()).orElse(null);
            // 跳过找不到用户的订阅
            if (user == null) {
                log.warn("[AdminAll] 订阅 {} 的用户 {} 不存在，跳过", sub.getId(), sub.getUserId());
                continue;
            }

            Map<String, Object> item = new HashMap<>();
            item.put("id", sub.getId());
            item.put("userId", sub.getUserId());
            item.put("userEmail", user.getEmail());
            item.put("userName", user.getUsername());
            item.put("name", sub.getName());
            item.put("regionId", sub.getRegionId());
            item.put("cityName", sub.getCityName());
            item.put("province", sub.getProvince());
            item.put("adm2", sub.getAdm2());
            item.put("alertType", sub.getAlertType());
            item.put("severityThreshold", sub.getSeverityThreshold());
            item.put("enabled", sub.getEnabled());
            item.put("emailNotify", sub.getEmailNotify());
            result.add(item);
        }

        log.info("[AdminAll] 返回 {} 条订阅数据", result.size());
        return Result.success(result);
    }

    private User getCurrentUser(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer "))
            return null;
        try {
            String email = jwtProvider.getEmailFromToken(auth.substring(7));
            return userRepository.findByEmail(email).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }
}
