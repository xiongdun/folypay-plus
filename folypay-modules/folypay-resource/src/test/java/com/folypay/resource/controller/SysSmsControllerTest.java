package com.folypay.resource.controller;

import com.folypay.common.core.constant.Constants;
import com.folypay.common.core.constant.GlobalConstants;
import com.folypay.common.core.domain.R;
import com.folypay.common.redis.utils.RedisUtils;
import org.dromara.sms4j.api.SmsBlend;
import org.dromara.sms4j.api.entity.SmsResponse;
import org.dromara.sms4j.core.factory.SmsFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.redisson.api.RedissonClient;
import org.springframework.context.support.StaticApplicationContext;

import java.time.Duration;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SysSmsControllerTest {

    @BeforeAll
    static void initSpringUtils() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("redissonClient", mock(RedissonClient.class));
        context.refresh();
        new cn.hutool.extra.spring.SpringUtil().setApplicationContext(context);
    }

    private final SysSmsController controller = new SysSmsController();

    @Test
    void sendsCodeWithNormalizedMexicoPhoneAndConfiguredBlend() {
        SmsBlend blend = mock(SmsBlend.class);
        SmsResponse response = new SmsResponse();
        response.setSuccess(true);
        ArgumentCaptor<LinkedHashMap<String, String>> templateVars = ArgumentCaptor.forClass(LinkedHashMap.class);
        when(blend.sendMessage(eq("525121233333"), eq(""), templateVars.capture())).thenReturn(response);

        try (MockedStatic<SmsFactory> factory = mockStatic(SmsFactory.class);
             MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            factory.when(() -> SmsFactory.getSmsBlend("config1")).thenReturn(blend);

            R<Void> result = controller.smsCaptcha("+52 512 123 3333");

            assertEquals(200, result.getCode());
            assertTrue(templateVars.getValue().get("code").matches("\\d{4}"));
            redis.verify(() -> RedisUtils.setCacheObject(
                eq(GlobalConstants.CAPTCHA_CODE_KEY + "525121233333"),
                eq(templateVars.getValue().get("code")),
                eq(Duration.ofMinutes(Constants.CAPTCHA_EXPIRATION))));
        }
    }

    @Test
    void sendFailureDoesNotCacheVerificationCode() {
        SmsBlend blend = mock(SmsBlend.class);
        SmsResponse response = new SmsResponse();
        response.setSuccess(false);
        response.setData("quota exceeded");
        when(blend.sendMessage(eq("525121233333"), anyString(), any(LinkedHashMap.class))).thenReturn(response);

        try (MockedStatic<SmsFactory> factory = mockStatic(SmsFactory.class);
             MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            factory.when(() -> SmsFactory.getSmsBlend("config1")).thenReturn(blend);

            R<Void> result = controller.smsCaptcha("512 123 3333");

            assertNotEquals(200, result.getCode());
            assertEquals("quota exceeded", result.getMsg());
            redis.verify(() -> RedisUtils.setCacheObject(anyString(), any(), any(Duration.class)), never());
        }
    }

    @Test
    void invalidPhoneIsRejectedWithoutCallingSmsProvider() {
        try (MockedStatic<SmsFactory> factory = mockStatic(SmsFactory.class);
             MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            R<Void> result = controller.smsCaptcha("abc");

            assertNotEquals(200, result.getCode());
            assertTrue(result.getMsg().contains("正确的手机号"));
            factory.verify(() -> SmsFactory.getSmsBlend(anyString()), never());
            redis.verify(() -> RedisUtils.setCacheObject(anyString(), any(), any(Duration.class)), never());
        }
    }
}
