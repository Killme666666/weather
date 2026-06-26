package un.com.backend.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.entity.User;
import un.com.backend.repository.UserRepository;
import un.com.backend.security.JwtProvider;
import un.com.backend.service.AlertMonitorService;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

/**
 * 预警测试 API 控制器
 */
@RestController
@RequestMapping("/api/v1/alerts")
public class AlertTestController {

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AlertMonitorService alertMonitorService;

    /**
     * 发送测试预警（模拟或真实）
     */
    @PostMapping("/test")
    public Result<?> sendTestAlert(@RequestBody Map<String, Object> alertData, HttpServletRequest request) {
        // 验证管理员权限
        User user = getCurrentUser(request);
        if (user == null || !user.isAdmin()) {
            return Result.error(403, "需要管理员权限");
        }

        // 调试日志：打印接收到的原始数据
        System.out.println("[AlertTest] 接收到的原始数据: " + alertData);

        String alertType = String.valueOf(alertData.get("alertType"));
        String location = alertData.get("lat") + "," + alertData.get("lon");
        String regionName = String.valueOf(alertData.get("regionName"));
        String province = alertData.get("province") != null ? String.valueOf(alertData.get("province")).trim() : null;
        String adm2 = alertData.get("adm2") != null ? String.valueOf(alertData.get("adm2")).trim() : null;

        // 空字符串视为null
        if (province != null && province.isEmpty())
            province = null;
        if (adm2 != null && adm2.isEmpty())
            adm2 = null;

        Boolean isRealTest = Boolean.TRUE.equals(alertData.get("isRealTest"));

        System.out.println("[AlertTest] 解析后: regionName=" + regionName + ", province=" + province + ", adm2=" + adm2
                + ", location=" + location);

        Map<String, Object> result = new HashMap<>();
        result.put("alertType", alertType);
        result.put("regionName", regionName);

        if (isRealTest) {
            // 真实测试：调用和风API进行监测，并强制发送邮件通知（测试目的）
            Map<String, Object> monitorResult = alertMonitorService.checkAlert(location, alertType);
            result.putAll(monitorResult);

            // 无论是否触发预警，都发送邮件通知（测试目的）
            // 使用用户选择的等级，而不是API返回的等级
            String userLevel = String.valueOf(alertData.getOrDefault("level", "YELLOW"));
            Map<String, Object> testResult = new HashMap<>();
            testResult.put("triggered", true);
            testResult.put("level", userLevel);
            testResult.put("message", monitorResult.getOrDefault("message", "实时监测数据"));
            alertMonitorService.sendAlertNotification(location, regionName, alertType, testResult, regionName, province,
                    adm2);

            result.put("emailSent", true);
            result.put("message", "实时监测完成，邮件通知已发送给订阅用户");
        } else {
            // 模拟测试：记录日志并发送邮件通知
            String level = String.valueOf(alertData.get("level"));
            String title = String.valueOf(alertData.get("title"));
            String content = String.valueOf(alertData.get("content"));

            System.out.println("[AlertTest] 管理员 " + user.getUsername() + " 发送模拟预警:");
            System.out.println("  区域: " + regionName);
            System.out.println("  类型: " + alertType);
            System.out.println("  等级: " + level);
            System.out.println("  标题: " + title);
            System.out.println("  内容: " + content);

            // 模拟触发预警，发送邮件通知
            Map<String, Object> simulateResult = new HashMap<>();
            simulateResult.put("triggered", true);
            simulateResult.put("level", level);
            simulateResult.put("message", title + " - " + content);
            alertMonitorService.sendAlertNotification(location, regionName, alertType, simulateResult, regionName,
                    province, adm2);

            result.put("triggered", true);
            result.put("level", level);
            result.put("title", title);
            result.put("content", content);
            result.put("emailSent", true);
            result.put("message", "模拟预警已发送，邮件通知已发送给订阅用户");
        }

        return Result.success(result);
    }

    /**
     * 实时监测预警
     */
    @PostMapping("/monitor")
    public Result<?> monitorAlert(@RequestBody Map<String, String> params, HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null || !user.isAdmin()) {
            return Result.error(403, "需要管理员权限");
        }

        String location = params.get("location");
        String alertType = params.get("alertType");

        if (location == null || alertType == null) {
            return Result.error("参数不完整");
        }

        Map<String, Object> result = alertMonitorService.checkAlert(location, alertType);
        return Result.success(result);
    }

    private User getCurrentUser(HttpServletRequest request) {
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
            String email = jwtProvider.getEmailFromToken(token);
            if (email != null) {
                return userRepository.findByEmail(email).orElse(null);
            }
        }
        return null;
    }
}
