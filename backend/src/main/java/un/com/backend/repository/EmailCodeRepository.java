package un.com.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import un.com.backend.entity.EmailVerificationCode;

import java.util.Optional;

@Repository
public interface EmailCodeRepository extends JpaRepository<EmailVerificationCode, Long> {
    Optional<EmailVerificationCode> findTopByEmailAndSceneAndIsUsedOrderByCreatedAtDesc(
            String email, EmailVerificationCode.Scene scene, Boolean isUsed);
}
