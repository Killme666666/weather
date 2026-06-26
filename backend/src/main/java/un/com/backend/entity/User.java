package un.com.backend.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(name = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 100)
    private String email;

    @Column(nullable = false)
    private String password;

    /** 用户显示名称 */
    @Column(length = 50)
    @Builder.Default
    private String username = "用户";

    /** 头像路径 (相对于 avatars/ 目录) */
    @Column(length = 255)
    private String avatar;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Role role = Role.CLIENT;

    @Builder.Default
    @Column(name = "is_enabled", nullable = false)
    private boolean isEnabled = true;

    @Builder.Default
    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts = 0;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum Role {
        CLIENT, ADMIN, SUPER_ADMIN
    }

    /**
     * 判断当前用户是否为超级管理员
     */
    public boolean isSuperAdmin() {
        return this.role == Role.SUPER_ADMIN;
    }

    /**
     * 判断当前用户是否为管理员（含超级管理员）
     */
    public boolean isAdmin() {
        return this.role == Role.ADMIN || this.role == Role.SUPER_ADMIN;
    }

    /** 返回前端安全的数据 */
    public Map<String, Object> toSafeMap() {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("id", id);
        map.put("email", email);
        map.put("username", username);
        map.put("avatar", avatar);
        map.put("role", role.name());
        map.put("lastLoginAt", lastLoginAt);
        map.put("createdAt", createdAt);
        return map;
    }
}
