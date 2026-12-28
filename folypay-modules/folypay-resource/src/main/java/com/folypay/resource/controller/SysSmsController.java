package com.folypay.resource.controller;


import cn.hutool.core.util.RandomUtil;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.folypay.common.core.constant.Constants;
import com.folypay.common.core.constant.GlobalConstants;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.PhoneNumberUtils;
import com.folypay.common.redis.annotation.RateLimiter;
import com.folypay.common.redis.utils.RedisUtils;
import com.folypay.common.web.core.BaseController;
import org.dromara.sms4j.api.SmsBlend;
import org.dromara.sms4j.api.entity.SmsResponse;
import org.dromara.sms4j.core.factory.SmsFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.LinkedHashMap;

/**
 * 短信功能
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/sms")
public class SysSmsController extends BaseController {

    /**
     * 短信验证码
     *
     * @param phoneNumber 用户手机号
     * @author xiongdun
     * @since 2026/12/12
     */
    @RateLimiter(key = "#phoneNumber", time = 60, count = 1)
    @GetMapping("/code")
    public R<Void> smsCaptcha(@NotBlank(message = "{user.phonenumber.not.blank}") String phoneNumber) {
        PhoneNumberUtils.PhoneIdentity identity;
        try {
            identity = PhoneNumberUtils.normalize(phoneNumber);
        } catch (ServiceException exception) {
            return R.fail("请输入正确的手机号！");
        }
        String normalizedPhone = identity.normalized();
        String key = GlobalConstants.CAPTCHA_CODE_KEY + normalizedPhone;
        String code = RandomUtil.randomNumbers(4);
        // 验证码模板id 自行处理 (查数据库或写死均可)
        String templateId = "";
        LinkedHashMap<String, String> map = new LinkedHashMap<>(1);
        map.put("code", code);
        SmsBlend smsBlend = SmsFactory.getSmsBlend("config1");
        SmsResponse smsResponse = smsBlend.sendMessage(normalizedPhone, templateId, map);
        if (smsResponse == null || !smsResponse.isSuccess()) {
            log.error("验证码短信发送异常 => {}", smsResponse);
            Object data = smsResponse == null ? null : smsResponse.getData();
            return R.fail(data == null ? "验证码短信发送失败" : data.toString());
        }
        RedisUtils.setCacheObject(key, code, Duration.ofMinutes(Constants.CAPTCHA_EXPIRATION));
        return R.ok();
    }

}
