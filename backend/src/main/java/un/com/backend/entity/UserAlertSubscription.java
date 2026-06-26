package un.com.backend.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_alert_subscriptions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserAlertSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 关联用户 */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 订阅名称 */
    @Column(length = 100)
    private String name;

    /** 关联区域ID (对应前端 RegionController 的 regionId) */
    @Column(name = "region_id", length = 20)
    private String regionId;

    /** 监测类型: WEATHER_ALERT, HIGH_TEMP, LOW_TEMP, HEAVY_RAIN, etc. */
    @Column(name = "alert_type", length = 30)
    private String alertType;

    /** 城市名称（用于模糊匹配） */
    @Column(name = "city_name", length = 50)
    private String cityName;

    /** 省份名称（用于区分同名城市） */
    @Column(name = "province", length = 50)
    private String province;

    /** 城市所属上级行政区（用于区分同名城市） */
    @Column(name = "adm2", length = 50)
    private String adm2;

    /** 中心纬度 */
    private Double latitude;

    /** 中心经度 */
    private Double longitude;

    /** 监测半径 (km) */
    @Column(name = "radius_km")
    private Double radiusKm;

    /** 震级阈值 (地震类型) */
    @Column(name = "magnitude_threshold")
    private Double magnitudeThreshold;

    /** 风速阈值 m/s (台风类型) */
    @Column(name = "wind_threshold")
    private Double windThreshold;

    /** 预警等级阈值: RED, ORANGE, YELLOW, BLUE */
    @Column(name = "severity_threshold", length = 10)
    private String severityThreshold;

    /** 是否启用 */
    @Builder.Default
    private Boolean enabled = true;

    /** 是否开启邮件通知 */
    @Column(name = "email_notify")
    @Builder.Default
    private Boolean emailNotify = true;

    /** 最后触发时间 */
    @Column(name = "last_triggered_at")
    private LocalDateTime lastTriggeredAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
