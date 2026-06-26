package un.com.backend.service;

import com.anji.captcha.model.common.ResponseModel;
import com.anji.captcha.model.vo.CaptchaVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service("myCaptchaService")
public class CaptchaService {

    @Autowired
    private com.anji.captcha.service.CaptchaService ajCaptchaService;

    /**
     * 验证人机验证码 (AJ-Captcha)
     * 
     * @param captchaVerification 验证码校验票据
     * @return 是否验证通过
     */
    public boolean verifyCaptcha(String captchaVerification) {
        log.info(">>>> [Captcha] 开始二次校验, 票据内容: {}", captchaVerification);

        if (captchaVerification == null || captchaVerification.isEmpty()) {
            log.warn(">>>> [Captcha] 校验失败: 票据为空");
            return false;
        }

        try {
            CaptchaVO captchaVO = new CaptchaVO();
            captchaVO.setCaptchaVerification(captchaVerification);

            ResponseModel responseModel = ajCaptchaService.verification(captchaVO);
            if (responseModel.isSuccess()) {
                log.info(">>>> [Captcha] 二次校验成功");
                return true;
            } else {
                log.error(">>>> [Captcha] 二次校验失败: {} (RepCode: {}, 票据: {})",
                        responseModel.getRepMsg(), responseModel.getRepCode(), captchaVerification);
                return false;
            }
        } catch (Exception e) {
            log.error(">>>> [Captcha] 二次校验发生系统异常", e);
            return false;
        }
    }
}
