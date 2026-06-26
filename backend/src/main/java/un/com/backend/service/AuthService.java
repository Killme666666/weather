package un.com.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import un.com.backend.dto.LoginRequest;
import un.com.backend.dto.RegisterRequest;
import un.com.backend.entity.EmailVerificationCode;
import un.com.backend.entity.User;
import un.com.backend.repository.EmailCodeRepository;
import un.com.backend.repository.UserRepository;
import un.com.backend.security.JwtProvider;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

@Slf4j
@Service
public class AuthService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailCodeRepository emailCodeRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private EmailService emailService;

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("myCaptchaService")
    private CaptchaService captchaService;

    @Transactional
    public void sendCode(String email, EmailVerificationCode.Scene scene, String ip) {
        // 生成6位验证码
        String code = String.format("%06d", new Random().nextInt(1000000));

        EmailVerificationCode verificationCode = EmailVerificationCode.builder()
                .email(email)
                .code(code)
                .scene(scene)
                .ipAddress(ip)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .isUsed(false)
                .build();

        emailCodeRepository.save(verificationCode);
        emailService.sendVerificationCode(email, code);
    }

    @Transactional
    public String register(RegisterRequest request, String ip) {
        log.info(">>>> 收到注册请求 - Email: {}, IP: {}", request.getEmail(), ip);

        // 前置非空检查
        if (request.getEmail() == null || request.getPassword() == null || request.getCode() == null) {
            throw new RuntimeException("注册信息不完整");
        }

        log.info(">>>> 校验参数 - Code: {}, CaptchaToken: {}", request.getCode(),
                (request.getCaptchaVerification() != null ? "已提供" : "未提供"));

        try {
            // 1. 验证人机验证码
            if (!captchaService.verifyCaptcha(request.getCaptchaVerification())) {
                log.warn(">>>> 注册拦截: 人机验证未通过");
                throw new RuntimeException("人机验证未通过");
            }
            log.info(">>>> 人机验证通过");

            // 2. 校验邮箱验证码
            log.info(">>>> 正在校验邮箱验证码: email={}, code={}", request.getEmail(), request.getCode());
            validateEmailCode(request.getEmail(), request.getCode(), EmailVerificationCode.Scene.REGISTER);
            log.info(">>>> 邮箱验证码校验通过");

            // 3. 检查用户是否存在
            if (userRepository.existsByEmail(request.getEmail())) {
                log.warn(">>>> 注册拦截: 邮箱已存在");
                throw new RuntimeException("该邮箱已被注册");
            }

            // 4. 创建用户
            User user = User.builder()
                    .email(request.getEmail())
                    .password(passwordEncoder.encode(request.getPassword()))
                    .role(User.Role.CLIENT)
                    .isEnabled(true)
                    .failedAttempts(0)
                    .build();

            log.info(">>>> 正在保存用户信息到数据库...");
            userRepository.save(user);
            log.info(">>>> 用户信息保存成功");

            return jwtProvider.createToken(user.getEmail(), user.getRole().name());
        } catch (RuntimeException e) {
            log.error(">>>> 注册业务异常: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error(">>>> 注册系统异常: ", e);
            throw new RuntimeException("系统内部错误: " + e.getMessage());
        }
    }

    public String login(LoginRequest request) {
        log.info(">>>> 收到登录请求 - Email: {}", request.getEmail());

        // 1. 验证人机验证码 (登录也开启人机验证，增加安全性)
        if (!captchaService.verifyCaptcha(request.getCaptchaVerification())) {
            throw new RuntimeException("人机验证未通过");
        }

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        if (!user.isEnabled()) {
            throw new RuntimeException("账户已被禁用");
        }

        // 密码登录
        if (request.getPassword() != null) {
            if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
                handleFailedLogin(user);
                throw new RuntimeException("密码错误");
            }
        } else if (request.getCode() != null) {
            // 验证码登录
            validateEmailCode(request.getEmail(), request.getCode(), EmailVerificationCode.Scene.LOGIN);
        } else {
            throw new RuntimeException("请输入密码或验证码");
        }

        resetFailedLogin(user);
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        return jwtProvider.createToken(user.getEmail(), user.getRole().name());
    }

    private void validateEmailCode(String email, String code, EmailVerificationCode.Scene scene) {
        EmailVerificationCode verificationCode = emailCodeRepository
                .findTopByEmailAndSceneAndIsUsedOrderByCreatedAtDesc(email, scene, false)
                .orElseThrow(() -> new RuntimeException("验证码不存在或已失效"));

        if (verificationCode.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("验证码已过期");
        }

        if (!verificationCode.getCode().equals(code)) {
            throw new RuntimeException("验证码错误");
        }

        verificationCode.setUsed(true);
        log.info(">>>> 正在执行 emailCodeRepository.save...");
        emailCodeRepository.save(verificationCode);
        log.info(">>>> emailCodeRepository.save 成功");
    }

    private void handleFailedLogin(User user) {
        user.setFailedAttempts(user.getFailedAttempts() + 1);
        if (user.getFailedAttempts() >= 5) {
            user.setLockedUntil(LocalDateTime.now().plusMinutes(30));
            log.warn("用户 {} 登录失败次数过多，账户锁定30分钟", user.getEmail());
        }
        userRepository.save(user);
    }

    private void resetFailedLogin(User user) {
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
    }

    @Transactional
    public void resetPassword(String email, String code, String newPassword, String captchaVerification) {
        log.info(">>>> 收到重置密码请求 - Email: {}", email);

        // 1. 验证人机验证码
        if (!captchaService.verifyCaptcha(captchaVerification)) {
            throw new RuntimeException("人机验证未通过");
        }

        // 2. 校验验证码
        validateEmailCode(email, code, EmailVerificationCode.Scene.FORGOT_PASSWORD);

        // 3. 查找用户
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // 3. 更新密码
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        log.info(">>>> 用户 {} 密码重置成功", email);
    }
}
