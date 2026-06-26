package un.com.backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import un.com.backend.entity.User;
import un.com.backend.entity.UserAlertSubscription;
import un.com.backend.repository.AlertSubscriptionRepository;
import un.com.backend.repository.UserRepository;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 预警订阅服务 - 管理用户订阅的监测区域
 */
@Service
public class AlertSubscriptionService {

    @Autowired
    private AlertSubscriptionRepository subscriptionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private RegionService regionService;

    /**
     * 获取订阅了指定位置、预警类型和等级的用户邮箱列表
     * 
     * @param location   格式: lat,lon 或 城市名
     * @param alertType  预警类型
     * @param alertLevel 预警等级 (BLUE, YELLOW, ORANGE, RED)
     * @param cityName   城市名称（可选，用于辅助匹配）
     * @param province   省份名称（可选，用于区分同名城市）
     * @param adm2       上级行政区（可选，用于区分同名城市）
     */
    public List<String> getSubscriberEmails(String location, String alertType, String alertLevel,
            String cityName, String province, String adm2) {
        List<UserAlertSubscription> subscriptions = subscriptionRepository.findByEnabledTrue();

        System.out.println("[AlertSubscription] 查询订阅用户: location=" + location + ", alertType=" + alertType
                + ", alertLevel=" + alertLevel + ", cityName=" + cityName
                + ", province=" + province + ", adm2=" + adm2);
        System.out.println("[AlertSubscription] 共有 " + subscriptions.size() + " 个启用的订阅");

        // 打印所有订阅信息用于调试
        for (UserAlertSubscription s : subscriptions) {
            System.out.println("  - 用户ID: " + s.getUserId()
                    + ", 城市: " + s.getCityName()
                    + ", 省份: " + s.getProvince()
                    + ", 坐标: " + s.getLatitude() + "," + s.getLongitude()
                    + ", 类型: " + s.getAlertType()
                    + ", 等级阈值: " + s.getSeverityThreshold()
                    + ", 邮件通知: " + s.getEmailNotify());
        }

        List<Long> userIds = subscriptions.stream()
                // 跳过孤立订阅（区域已被删除）
                .filter(s -> s.getRegionId() != null && isRegionExist(s.getUserId(), s.getRegionId()))
                .filter(s -> matchesLocation(s, location, cityName, province, adm2))
                .filter(s -> alertTypeMatches(s.getAlertType(), alertType))
                .filter(s -> alertLevelMatches(s.getSeverityThreshold(), alertLevel))
                .filter(s -> Boolean.TRUE.equals(s.getEmailNotify()))
                .map(UserAlertSubscription::getUserId)
                .distinct()
                .collect(Collectors.toList());

        System.out.println("[AlertSubscription] 匹配到 " + userIds.size() + " 个用户");

        if (userIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> emails = userRepository.findAllById(userIds).stream()
                .filter(User::isEnabled)
                .map(User::getEmail)
                .collect(Collectors.toList());

        System.out.println("[AlertSubscription] 将发送邮件至: " + emails);
        return emails;
    }

    /**
     * 兼容旧调用（无省市信息）
     */
    public List<String> getSubscriberEmails(String location, String alertType, String alertLevel, String cityName) {
        return getSubscriberEmails(location, alertType, alertLevel, cityName, null, null);
    }

    /**
     * 位置匹配（支持省市区分同名城市 + 坐标模糊匹配）
     */
    private boolean matchesLocation(UserAlertSubscription sub, String location, String cityName,
            String province, String adm2) {
        // 1. 优先城市名称精确匹配
        if (cityName != null && !cityName.isEmpty() && sub.getCityName() != null && !sub.getCityName().isEmpty()) {
            String normalizedTarget = normalizeCityName(cityName);
            String normalizedSub = normalizeCityName(sub.getCityName());
            boolean nameMatch = normalizedTarget.equals(normalizedSub);

            if (nameMatch) {
                // 城市名匹配后，检查省市是否一致（解决同名城市问题）
                boolean targetHasProvince = province != null && !province.isEmpty();
                boolean subHasProvince = sub.getProvince() != null && !sub.getProvince().isEmpty();

                // 如果目标有省份信息
                if (targetHasProvince) {
                    if (subHasProvince) {
                        // 双方都有省份，必须匹配
                        boolean provinceMatch = normalizeProvince(province)
                                .equals(normalizeProvince(sub.getProvince()));
                        if (!provinceMatch) {
                            System.out.println("  省份不匹配: 订阅[" + sub.getProvince() + "] vs 目标[" + province + "]");
                            return false;
                        }
                        // 省份匹配后，检查 adm2
                        if (adm2 != null && !adm2.isEmpty() && sub.getAdm2() != null && !sub.getAdm2().isEmpty()) {
                            boolean adm2Match = normalizeCityName(adm2).equals(normalizeCityName(sub.getAdm2()));
                            if (!adm2Match) {
                                System.out.println("  上级行政区不匹配: 订阅[" + sub.getAdm2() + "] vs 目标[" + adm2 + "]");
                                return false;
                            }
                        }
                    } else {
                        // 目标有省份但订阅没有，使用坐标距离辅助判断
                        // 如果坐标距离超过1度（约100公里），认为不是同一城市
                        if (sub.getLatitude() != null && sub.getLongitude() != null && location != null) {
                            try {
                                String[] parts = location.split(",");
                                if (parts.length == 2) {
                                    double tarLat = Double.parseDouble(parts[0].trim());
                                    double tarLon = Double.parseDouble(parts[1].trim());
                                    double distance = Math.abs(sub.getLatitude() - tarLat)
                                            + Math.abs(sub.getLongitude() - tarLon);
                                    if (distance > 1.0) {
                                        System.out.println("  同名城市但坐标距离过远，跳过: 订阅[" + sub.getCityName() + "("
                                                + sub.getLatitude() + "," + sub.getLongitude() + ")] vs 目标[" + cityName
                                                + "(" + tarLat + "," + tarLon + ")]");
                                        return false;
                                    }
                                }
                            } catch (NumberFormatException ignored) {
                            }
                        }
                        System.out.println("  城市名匹配(订阅无省份): 订阅[" + sub.getCityName() + "] vs 目标[" + province + " "
                                + cityName + "]");
                        return true;
                    }
                }
                // 双方都没有省份信息，或目标无省份信息，仅按城市名匹配
                System.out.println("  城市名匹配: 订阅[" + sub.getCityName() + "] vs 目标[" + cityName + "]");
                return true;
            }
            // 城市名已设置但不匹配，直接返回 false
            return false;
        }

        // 2. 坐标精确匹配（当订阅没有设置城市名，或目标没有城市名时，回退到坐标匹配）
        if (sub.getLatitude() != null && sub.getLongitude() != null && location != null) {
            try {
                String[] parts = location.split(",");
                if (parts.length == 2) {
                    double tarLat = Double.parseDouble(parts[0].trim());
                    double tarLon = Double.parseDouble(parts[1].trim());

                    // 使用较小的匹配范围：0.1度（约10公里）
                    double matchThreshold = 0.1;

                    boolean coordMatch = Math.abs(sub.getLatitude() - tarLat) < matchThreshold
                            && Math.abs(sub.getLongitude() - tarLon) < matchThreshold;

                    if (coordMatch) {
                        System.out.println("  坐标匹配: 订阅(" + sub.getLatitude() + "," + sub.getLongitude()
                                + ") vs 目标(" + tarLat + "," + tarLon + ")");
                        return true;
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        }

        return false;
    }

    /**
     * 标准化城市名称（去除市、区、县等后缀）
     */
    private String normalizeCityName(String name) {
        if (name == null)
            return "";
        return name.replace("市", "")
                .replace("区", "")
                .replace("县", "")
                .replace("镇", "")
                .trim();
    }

    /**
     * 标准化省份名称（去除"省"、"市"、"自治区"等后缀）
     */
    private String normalizeProvince(String name) {
        if (name == null)
            return "";
        return name.replace("省", "")
                .replace("市", "")
                .replace("自治区", "")
                .replace("壮族", "")
                .replace("回族", "")
                .replace("维吾尔", "")
                .trim();
    }

    /**
     * 预警类型匹配
     */
    private boolean alertTypeMatches(String subType, String alertType) {
        if (subType == null || alertType == null)
            return false;
        // WEATHER_ALERT 匹配所有官方预警
        if ("WEATHER_ALERT".equals(subType))
            return true;
        // 精确匹配
        return subType.equals(alertType);
    }

    /**
     * 预警等级阈值匹配
     * 订阅的等级必须 >= 预警的等级
     * 等级顺序: RED > ORANGE > YELLOW > BLUE
     */
    private boolean alertLevelMatches(String subLevel, String alertLevel) {
        // 如果订阅没有设置等级阈值，默认匹配所有等级
        if (subLevel == null || subLevel.isEmpty()) {
            return true;
        }
        // 如果预警没有等级，默认为 YELLOW
        if (alertLevel == null || alertLevel.isEmpty()) {
            alertLevel = "YELLOW";
        }

        int subOrdinal = getLevelOrdinal(subLevel);
        int alertOrdinal = getLevelOrdinal(alertLevel);

        boolean match = subOrdinal <= alertOrdinal;
        if (!match) {
            System.out.println("  等级不匹配: 订阅[" + subLevel + "] vs 预警[" + alertLevel + "]");
        }
        return match;
    }

    /**
     * 检查用户的区域是否仍然存在（排除已删除区域的孤立订阅）
     */
    private boolean isRegionExist(Long userId, String regionId) {
        if (regionService == null) return true; // 未注入时放行
        return regionService.getUserRegions(userId).stream()
                .anyMatch(r -> regionId.equals(r.get("regionId")));
    }

    /**
     * 获取等级的序号（数值越大等级越高）
     */
    private int getLevelOrdinal(String level) {
        switch (level.toUpperCase()) {
            case "RED":
                return 4;
            case "ORANGE":
                return 3;
            case "YELLOW":
                return 2;
            case "BLUE":
                return 1;
            default:
                return 0;
        }
    }

    /**
     * 获取用户的所有订阅
     */
    public List<UserAlertSubscription> getUserSubscriptions(Long userId) {
        return subscriptionRepository.findByUserId(userId);
    }
}
