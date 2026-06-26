package un.com.backend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import un.com.backend.entity.User;
import un.com.backend.repository.UserRepository;

import java.util.Optional;

/**
 * 应用启动时自动初始化管理员账户
 * - YOUR_SUPER_ADMIN_EMAIL_HERE 为超级管理员（最高权限）
 * - YOUR_ADMIN_EMAIL_HERE 为普通管理员（如不存在则创建）
 */
@Slf4j
@Component
public class AdminUserInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** 超级管理员邮箱 */
    // private static final String SUPER_ADMIN_EMAIL =
    // "YOUR_SUPER_ADMIN_EMAIL_HERE";
    // private static final String SUPER_ADMIN_DEFAULT_PASSWORD =
    // "YOUR_SUPER_ADMIN_PASSWORD_HERE";

    @Override
    public void run(String... args) {
        // // 1. 确保超级管理员存在
        // initSuperAdmin();
        //
        // // 2. 确保普通管理员存在
        // initNormalAdmin();
    }

    // private void initSuperAdmin() {
    // Optional<User> existing = userRepository.findByEmail(SUPER_ADMIN_EMAIL);
    // if (existing.isPresent()) {
    // User user = existing.get();
    // if (user.getRole() != User.Role.SUPER_ADMIN) {
    // user.setRole(User.Role.SUPER_ADMIN);
    // userRepository.save(user);
    // log.info("[Admin] 已将 {} 升级为超级管理员", SUPER_ADMIN_EMAIL);
    // } else {
    // log.info("[Admin] 超级管理员 {} 已存在", SUPER_ADMIN_EMAIL);
    // }
    // } else {
    // User superAdmin = User.builder()
    // .email(SUPER_ADMIN_EMAIL)
    // .password(passwordEncoder.encode(SUPER_ADMIN_DEFAULT_PASSWORD))
    // .username("超级管理员")
    // .role(User.Role.SUPER_ADMIN)
    // .isEnabled(true)
    // .build();
    // userRepository.save(superAdmin);
    // log.info("========================================");
    // log.info("[Admin] 已自动创建超级管理员账户:");
    // log.info("[Admin] 账号: {}", SUPER_ADMIN_EMAIL);
    // log.info("[Admin] 密码: {}", SUPER_ADMIN_DEFAULT_PASSWORD);
    // log.info("[Admin] 请及时修改默认密码！");
    // log.info("========================================");
    // }
    // }

    // private void initNormalAdmin() {
    // boolean hasNormalAdmin = userRepository.findAll().stream()
    // .anyMatch(u -> u.getRole() == User.Role.ADMIN);
    //
    // if (!hasNormalAdmin) {
    // User admin = User.builder()
    // .email("admin@weather.com")
    // .password(passwordEncoder.encode("admin123"))
    // .username("管理员")
    // .role(User.Role.ADMIN)
    // .isEnabled(true)
    // .build();
    // userRepository.save(admin);
    // log.info("========================================");
    // log.info("[Admin] 已自动创建普通管理员账户:");
    // log.info("[Admin] 账号: admin@weather.com");
    // log.info("[Admin] 密码: admin123");
    // log.info("[Admin] 请及时修改默认密码！");
    // log.info("========================================");
    // } else {
    // log.info("[Admin] 已存在普通管理员账户，跳过初始化");
    // }
    // }
}
