package un.com.backend.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.LoginRequest;
import un.com.backend.dto.RegisterRequest;
import un.com.backend.dto.Result;
import un.com.backend.entity.EmailVerificationCode;
import un.com.backend.service.AuthService;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.HashMap;
import java.util.Map;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import un.com.backend.service.WeatherDataService;
import org.springframework.web.bind.annotation.PostMapping;

@Slf4j
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private WeatherDataService weatherDataService;

    @PostMapping("/test-weather-update")
    public Result<String> testWeatherUpdate() {
        new Thread(() -> weatherDataService.autoUpdateGfsData()).start();
        return Result.success("天气数据更新任务已在后台启动");
    }

    @GetMapping("/weather-icons")
    public Result<List<String>> getWeatherIcons() {
        try {
            // 获取项目根目录下的 frontend/public/天气图标 目录
            // 考虑不同运行环境，尝试多种路径
            String[] possiblePaths = {
                    "../frontend/public/天气图标",
                    "frontend/public/天气图标",
                    "./public/天气图标"
            };

            File directory = null;
            for (String path : possiblePaths) {
                File dir = new File(path);
                if (dir.exists() && dir.isDirectory()) {
                    directory = dir;
                    break;
                }
            }

            if (directory == null) {
                // 如果没找到，返回一个默认列表或空列表
                return Result.success(new ArrayList<>());
            }

            File[] files = directory.listFiles();
            if (files == null) {
                return Result.success(new ArrayList<>());
            }

            List<String> icons = Arrays.stream(files)
                    .filter(File::isFile)
                    .map(f -> "/天气图标/" + f.getName())
                    .collect(Collectors.toList());

            return Result.success(icons);
        } catch (Exception e) {
            return Result.error("获取图标列表失败: " + e.getMessage());
        }
    }

    @GetMapping("/ping")
    public Result<String> ping() {
        return Result.success("pong");
    }

    @PostMapping("/send-code")
    public Result<?> sendCode(@RequestParam String email, @RequestParam EmailVerificationCode.Scene scene,
            HttpServletRequest request) {
        authService.sendCode(email, scene, request.getRemoteAddr());
        return Result.success("验证码已发送");
    }

    @PostMapping("/register")
    public Result<Map<String, String>> register(@Valid @RequestBody RegisterRequest registerRequest,
            HttpServletRequest request) {
        System.out.println("进入注册控制器: " + registerRequest);
        String token = authService.register(registerRequest, request.getRemoteAddr());
        Map<String, String> data = new HashMap<>();
        data.put("token", token);
        return Result.success(data);
    }

    @PostMapping("/login")
    public Result<Map<String, String>> login(@Valid @RequestBody LoginRequest loginRequest) {
        String token = authService.login(loginRequest);
        Map<String, String> data = new HashMap<>();
        data.put("token", token);
        return Result.success(data);
    }

    @PostMapping("/reset-password")
    public Result<?> resetPassword(@RequestBody Map<String, String> request) {
        authService.resetPassword(
                request.get("email"),
                request.get("code"),
                request.get("password"),
                request.get("captchaVerification"));
        return Result.success("密码重置成功");
    }
}
