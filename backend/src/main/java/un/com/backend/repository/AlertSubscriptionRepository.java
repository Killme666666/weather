package un.com.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import un.com.backend.entity.UserAlertSubscription;

import java.util.List;
import java.util.Optional;

/**
 * 预警订阅 Repository
 */
@Repository
public interface AlertSubscriptionRepository extends JpaRepository<UserAlertSubscription, Long> {

    List<UserAlertSubscription> findByUserId(Long userId);

    List<UserAlertSubscription> findByUserIdAndEnabledTrue(Long userId);

    Optional<UserAlertSubscription> findByUserIdAndRegionId(Long userId, String regionId);

    List<UserAlertSubscription> findByEnabledTrue();

    /** 按区域ID删除所有关联订阅（区域删除时级联清理） */
    @Transactional
    void deleteByRegionId(String regionId);

    /** 按区域ID查询所有关联订阅 */
    List<UserAlertSubscription> findByRegionId(String regionId);

    /** 查询用户指定区域+监测类型的已有订阅（用于去重） */
    Optional<UserAlertSubscription> findByUserIdAndRegionIdAndAlertType(Long userId, String regionId, String alertType);
}
