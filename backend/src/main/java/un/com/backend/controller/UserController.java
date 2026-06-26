package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import un.com.backend.dto.Result;
import un.com.backend.entity.EmailVerificationCode;
import un.com.backend.entity.User;
import un.com.backend.repository.EmailCodeRepository;
import un.com.backend.repository.UserRepository;
import un.com.backend.security.JwtProvider;
import un.com.backend.service.EmailService;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;
    private final JwtProvider jwtProvider;
    private final EmailService emailService;
    private final EmailCodeRepository emailCodeRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    /** 获取当前用户信息 */
    @GetMapping("/profile")
    public Result<Map<String, Object>> profile(HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        return Result.success(user.toSafeMap());
    }

    /** 修改用户名 */
    @PutMapping("/username")
    public Result<?> updateUsername(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        String newName = body.get("username");
        if (newName == null || newName.trim().isEmpty())
            return Result.error("用户名不能为空");
        user.setUsername(newName.trim());
        userRepository.save(user);
        return Result.success("用户名已更新");
    }

    // ==================== 验证码辅助 ====================

    /** 发送验证码到当前邮箱 (用于改密码/改邮箱) */
    @PostMapping("/send-verify-code")
    public Result<?> sendVerifyCode(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        String scene = body.getOrDefault("scene", "CHANGE_PASSWORD");
        String targetEmail = user.getEmail();
        try {
            emailService.generateAndSendCode(targetEmail,
                    EmailVerificationCode.Scene.valueOf(scene), request.getRemoteAddr());
            return Result.success("验证码已发送到 " + maskEmail(targetEmail));
        } catch (Exception e) {
            log.error("发送验证码失败: {}", e.getMessage());
            return Result.error("发送失败: " + e.getMessage());
        }
    }

    /** 验证验证码 */
    @PostMapping("/verify-code")
    public Result<?> verifyCode(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        String code = body.get("code");
        String scene = body.getOrDefault("scene", "CHANGE_PASSWORD");
        if (code == null || code.trim().isEmpty())
            return Result.error("验证码不能为空");

        boolean ok = emailService.verifyCode(user.getEmail(), code, EmailVerificationCode.Scene.valueOf(scene));
        if (!ok)
            return Result.error("验证码错误或已过期");
        return Result.success("验证成功");
    }

    // ==================== 修改密码 (需要验证码) ====================

    /** 修改密码 (需先发送验证码并验证) */
    @PutMapping("/password")
    public Result<?> updatePassword(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        String code = body.get("code");
        String newPwd = body.get("newPassword");
        if (code == null || newPwd == null)
            return Result.error("参数不完整");

        // 验证验证码
        boolean ok = emailService.verifyCode(user.getEmail(), code, EmailVerificationCode.Scene.CHANGE_PASSWORD);
        if (!ok)
            return Result.error("验证码错误或已过期");

        user.setPassword(passwordEncoder.encode(newPwd));
        userRepository.save(user);
        return Result.success("密码已更新");
    }

    // ==================== 修改邮箱 (需要验证码) ====================

    /** 修改邮箱 (需验证当前邮箱的验证码，也要验证新邮箱) */
    @PutMapping("/email")
    public Result<?> updateEmail(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        String code = body.get("code");
        String newEmail = body.get("email");
        if (code == null || newEmail == null)
            return Result.error("参数不完整");
        newEmail = newEmail.trim();
        if (userRepository.existsByEmail(newEmail))
            return Result.error("邮箱已被使用");

        // 验证当前邮箱的验证码
        boolean ok = emailService.verifyCode(user.getEmail(), code, EmailVerificationCode.Scene.CHANGE_EMAIL);
        if (!ok)
            return Result.error("验证码错误或已过期");

        user.setEmail(newEmail);
        userRepository.save(user);
        return Result.success("邮箱已更新");
    }

    /** 上传头像 */
    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Map<String, String>> uploadAvatar(@RequestParam("file") MultipartFile file,
            HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null)
            return Result.error(401, "未登录");
        if (file.isEmpty())
            return Result.error("文件为空");

        try {
            String avatarDir = uploadDir + "/avatars";
            Path dirPath = Paths.get(avatarDir);
            if (!Files.exists(dirPath))
                Files.createDirectories(dirPath);

            String ext = getExt(file.getOriginalFilename());
            if (!List.of("jpg", "jpeg", "png", "gif", "webp").contains(ext.toLowerCase())) {
                return Result.error("仅支持 jpg/png/gif/webp 格式");
            }

            // 使用邮箱作为文件名（将特殊字符替换为下划线），便于识别和管理
            String emailSafe = user.getEmail().replace("@", "_at_").replace(".", "_");
            String filename = emailSafe + "." + ext.toLowerCase();
            Path targetPath = dirPath.resolve(filename);

            // 删除该用户的旧头像文件（如果有不同扩展名的旧文件）
            try (var stream = Files.list(dirPath)) {
                stream.filter(p -> p.getFileName().toString().startsWith(emailSafe + "."))
                        .filter(p -> !p.equals(targetPath))
                        .forEach(p -> {
                            try {
                                Files.delete(p);
                            } catch (IOException ignored) {
                            }
                        });
            }

            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            String avatarPath = "uploads/avatars/" + filename;
            user.setAvatar(avatarPath);
            userRepository.save(user);

            Map<String, String> data = new HashMap<>();
            data.put("avatar", avatarPath);
            return Result.success(data);
        } catch (IOException e) {
            log.error("头像上传失败: {}", e.getMessage());
            return Result.error("上传失败: " + e.getMessage());
        }
    }

    @GetMapping("/list")
    public Result<List<Map<String, Object>>> listUsers(HttpServletRequest request) {
        User user = getCurrentUser(request);
        if (user == null || !user.isAdmin())
            return Result.error(403, "无权限");
        List<Map<String, Object>> users = new ArrayList<>();
        userRepository.findAll().forEach(u -> users.add(u.toSafeMap()));
        return Result.success(users);
    }

    /** 新增用户 */
    @PostMapping("/add")
    public Result<?> addUser(@RequestBody Map<String, String> body, HttpServletRequest request) {
        User admin = getCurrentUser(request);
        if (admin == null || !admin.isAdmin())
            return Result.error(403, "无权限");

        String username = body.get("username");
        String password = body.get("password");
        String nickname = body.get("nickname");
        String avatar = body.get("avatar");

        if (username == null || username.trim().isEmpty())
            return Result.error("账户名不能为空");
        if (password == null || password.trim().isEmpty())
            return Result.error("密码不能为空");
        if (nickname == null || nickname.trim().isEmpty())
            return Result.error("昵称不能为空");

        // 检查用户名是否已存在
        if (userRepository.findByUsername(username.trim()).isPresent())
            return Result.error("账户名已存在");

        User newUser = new User();
        newUser.setUsername(nickname.trim()); // 使用昵称作为显示名
        newUser.setPassword(passwordEncoder.encode(password));
        newUser.setAvatar(avatar);
        newUser.setRole(User.Role.CLIENT);
        newUser.setEmail(username.trim() + "@placeholder.com"); // 临时邮箱
        newUser.setEnabled(true);
        userRepository.save(newUser);

        return Result.success("用户创建成功");
    }

    /** 修改用户（只能改昵称和头像） */
    @PutMapping("/update/{id}")
    public Result<?> updateUser(@PathVariable Long id, @RequestBody Map<String, String> body,
            HttpServletRequest request) {
        User admin = getCurrentUser(request);
        if (admin == null || !admin.isAdmin())
            return Result.error(403, "无权限");

        User user = userRepository.findById(id).orElse(null);
        if (user == null)
            return Result.error("用户不存在");

        String nickname = body.get("nickname");
        String avatar = body.get("avatar");

        if (nickname != null && !nickname.trim().isEmpty())
            user.setUsername(nickname.trim()); // 更新显示名
        if (avatar != null)
            user.setAvatar(avatar);

        userRepository.save(user);
        return Result.success("用户信息已更新");
    }

    /** 删除用户 */
    @DeleteMapping("/delete/{id}")
    public Result<?> deleteUser(@PathVariable Long id, HttpServletRequest request) {
        User admin = getCurrentUser(request);
        if (admin == null || !admin.isAdmin())
            return Result.error(403, "无权限");

        User user = userRepository.findById(id).orElse(null);
        if (user == null)
            return Result.error("用户不存在");

        // 不能删除自己
        if (user.getId().equals(admin.getId()))
            return Result.error("不能删除自己的账户");

        userRepository.delete(user);
        return Result.success("用户已删除");
    }

    /** 重置密码（密码对管理员不可见） */
    @PostMapping("/reset-password/{id}")
    public Result<Map<String, String>> resetPassword(@PathVariable Long id, HttpServletRequest request) {
        User admin = getCurrentUser(request);
        if (admin == null || !admin.isAdmin())
            return Result.error(403, "无权限");

        User user = userRepository.findById(id).orElse(null);
        if (user == null)
            return Result.error("用户不存在");

        // 生成随机密码
        String newPassword = generateRandomPassword();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        Map<String, String> data = new HashMap<>();
        data.put("newPassword", newPassword);
        return Result.success(data);
    }

    /**
     * 修改用户角色（升降级）
     * - 只有超级管理员可以操作
     * - 不能修改自己的角色
     * - 不能将其他用户升级为超级管理员
     */
    @PutMapping("/role/{id}")
    public Result<?> updateRole(@PathVariable Long id, @RequestBody Map<String, String> body,
            HttpServletRequest request) {
        User operator = getCurrentUser(request);
        if (operator == null || !operator.isSuperAdmin())
            return Result.error(403, "只有超级管理员可以修改用户角色");

        User user = userRepository.findById(id).orElse(null);
        if (user == null)
            return Result.error("用户不存在");

        // 不能修改自己的角色
        if (user.getId().equals(operator.getId()))
            return Result.error("不能修改自己的角色");

        String newRoleStr = body.get("role");
        if (newRoleStr == null || newRoleStr.trim().isEmpty())
            return Result.error("角色不能为空");

        User.Role newRole;
        try {
            newRole = User.Role.valueOf(newRoleStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return Result.error("无效的角色: " + newRoleStr);
        }

        // 不能将其他用户升级为超级管理员
        if (newRole == User.Role.SUPER_ADMIN)
            return Result.error("不能将其他用户升级为超级管理员");

        user.setRole(newRole);
        userRepository.save(user);
        return Result.success("用户角色已更新为: " + newRole.name());
    }

    private String generateRandomPassword() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
        StringBuilder sb = new StringBuilder();
        Random random = new Random();
        for (int i = 0; i < 8; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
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

    private String maskEmail(String email) {
        if (email == null || !email.contains("@"))
            return email;
        String[] parts = email.split("@");
        String name = parts[0];
        if (name.length() <= 3)
            return name.charAt(0) + "***@" + parts[1];
        return name.substring(0, 3) + "***@" + parts[1];
    }

    private String getExt(String filename) {
        if (filename == null || !filename.contains("."))
            return "";
        return filename.substring(filename.lastIndexOf('.') + 1);
    }
}
