package un.com.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import un.com.backend.entity.EmailVerificationCode;
import un.com.backend.repository.EmailCodeRepository;

import javax.mail.internet.MimeMessage;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final EmailCodeRepository emailCodeRepository;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Async
    public void sendVerificationCode(String to, String code) {
        if (mailSender == null) {
            log.warn("邮件服务未配置，无法发送验证码 [{}] 到 [{}]", code, to);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail, "Meteorological System");
            helper.setTo(to);
            helper.setSubject("【气象可视化分析平台】验证身份");

            // 构建高级 HTML 格式
            String htmlContent = "<div style='max-width: 600px; margin: 20px auto; font-family: \"Segoe UI\", Tahoma, Geneva, Verdana, sans-serif; border: 1px solid #e0e0e0; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 15px rgba(0,0,0,0.05);'>"
                    +
                    "<div style='background: linear-gradient(135deg, #1e3c72 0%, #2a5298 100%); padding: 30px; text-align: center;'>"
                    +
                    "<h1 style='color: #ffffff; margin: 0; font-size: 24px; letter-spacing: 1px;'>身份验证</h1>" +
                    "</div>" +
                    "<div style='padding: 40px; background-color: #ffffff;'>" +
                    "<p style='color: #333333; font-size: 16px; line-height: 1.6;'>您好，</p>" +
                    "<p style='color: #666666; font-size: 14px; line-height: 1.6;'>感谢您使用气象数据可视化分析平台。我们收到了您的验证请求，请使用以下验证码完成操作：</p>"
                    +
                    "<div style='background-color: #f8f9fa; border-radius: 8px; padding: 20px; text-align: center; margin: 30px 0; border: 1px dashed #2a5298;'>"
                    +
                    "<span style='font-size: 36px; font-weight: bold; color: #2a5298; letter-spacing: 8px;'>" + code
                    + "</span>" +
                    "</div>" +
                    "<p style='color: #999999; font-size: 12px;'>* 该验证码在 5 分钟内有效，请勿将验证码告知他人。</p>" +
                    "</div>" +
                    "<div style='background-color: #fcfcfc; padding: 20px; text-align: center; border-top: 1px solid #eeeeee;'>"
                    +
                    "<p style='color: #bbbbbb; font-size: 12px; margin: 0;'>此邮件由系统自动发出，请勿直接回复。</p>" +
                    "</div>" +
                    "</div>";

            helper.setText(htmlContent, true);
            mailSender.send(message);
            log.info("高级 HTML 验证码已异步发送至: {}", to);
        } catch (Exception e) {
            log.error("邮件发送失败: {}", e.getMessage());
        }
    }

    /** 生成6位验证码并发送 */
    public String generateAndSendCode(String email, EmailVerificationCode.Scene scene, String ip) {
        String code = String.format("%06d", new java.util.Random().nextInt(1000000));

        EmailVerificationCode vc = EmailVerificationCode.builder()
                .email(email)
                .code(code)
                .scene(scene)
                .ipAddress(ip != null ? ip : "0.0.0.0")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .isUsed(false)
                .build();

        emailCodeRepository.save(vc);
        sendVerificationCode(email, code);
        return code;
    }

    /** 验证验证码 */
    public boolean verifyCode(String email, String code, EmailVerificationCode.Scene scene) {
        Optional<EmailVerificationCode> opt = emailCodeRepository
                .findTopByEmailAndSceneAndIsUsedOrderByCreatedAtDesc(email, scene, false);
        if (opt.isEmpty())
            return false;

        EmailVerificationCode vc = opt.get();
        if (vc.getExpiresAt() != null && vc.getExpiresAt().isBefore(LocalDateTime.now()))
            return false;
        if (!vc.getCode().equals(code))
            return false;

        vc.setUsed(true);
        emailCodeRepository.save(vc);
        return true;
    }

    /** 发送预警通知邮件 */
    @Async
    public void sendAlertNotification(String to, String subject, String htmlContent) {
        if (mailSender == null) {
            log.warn("邮件服务未配置，无法发送预警通知到 [{}]", to);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail, "气象监测平台");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            mailSender.send(message);
            log.info("预警通知邮件已发送至: {}", to);
        } catch (Exception e) {
            log.error("预警通知邮件发送失败: {}", e.getMessage());
        }
    }
}
