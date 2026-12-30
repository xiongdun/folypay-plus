package com.folypay.auth.service;

import cn.hutool.crypto.digest.BCrypt;
import com.folypay.auth.form.RegisterBody;
import com.folypay.auth.properties.CaptchaProperties;
import com.folypay.auth.properties.UserPasswordProperties;
import com.folypay.common.core.constant.GlobalConstants;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.exception.user.CaptchaException;
import com.folypay.common.core.exception.user.CaptchaExpireException;
import com.folypay.common.redis.utils.RedisUtils;
import com.folypay.system.api.RemoteSocialService;
import com.folypay.system.api.RemoteUserService;
import com.folypay.system.api.domain.bo.RemoteUserBo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RedissonClient;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SysLoginServiceTest {

    @BeforeAll
    static void initSpringUtils() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("redissonClient", mock(RedissonClient.class));
        context.refresh();
        new cn.hutool.extra.spring.SpringUtil().setApplicationContext(context);
    }

    @Mock
    private RemoteUserService remoteUserService;
    @Mock
    private RemoteSocialService remoteSocialService;

    private SysLoginService service;

    @BeforeEach
    void setUp() {
        CaptchaProperties captchaProperties = new CaptchaProperties();
        captchaProperties.setEnabled(false);
        service = spy(new SysLoginService(captchaProperties));
        ReflectionTestUtils.setField(service, "devFixedCode", "");
        ReflectionTestUtils.setField(service, "remoteUserService", remoteUserService);
        ReflectionTestUtils.setField(service, "remoteSocialService", remoteSocialService);
        UserPasswordProperties passwordProperties = new UserPasswordProperties();
        passwordProperties.setMaxRetryCount(5);
        passwordProperties.setLockTime(10);
        ReflectionTestUtils.setField(service, "userPasswordProperties", passwordProperties);
        lenient().doNothing().when(service).recordLoginInfo(anyString(), anyString(), anyString());
    }

    @Test
    void registerStoresNormalizedPhoneAfterSmsCodeVerification() {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + "525121233333";
        when(remoteUserService.registerUserInfo(any())).thenReturn(true);
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(key)).thenReturn("1234");
            service.register(registerBody("+52 512 123 3333", "1234", null));

            ArgumentCaptor<RemoteUserBo> captor = ArgumentCaptor.forClass(RemoteUserBo.class);
            verify(remoteUserService).registerUserInfo(captor.capture());
            RemoteUserBo saved = captor.getValue();
            assertEquals("525121233333", saved.getUserName());
            assertEquals("525121233333", saved.getNickName());
            assertEquals("525121233333", saved.getPhoneNumber());
            assertEquals("app_user", saved.getUserType());
            assertTrue(BCrypt.checkpw("secret123", saved.getPassword()));
            redis.verify(() -> RedisUtils.deleteObject(key));
        }
    }

    @Test
    void developmentFixedCodeRegistersWithoutPriorSmsSendOrRedisEntry() {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + "525121233333";
        ReflectionTestUtils.setField(service, "devFixedCode", "1234");
        when(remoteUserService.registerUserInfo(any())).thenReturn(true);
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            service.register(registerBody("5121233333", "1234", null));

            verify(remoteUserService).registerUserInfo(any());
            redis.verify(() -> RedisUtils.getCacheObject(key), never());
            redis.verify(() -> RedisUtils.deleteObject(key));
        }
    }

    @Test
    void registerRejectsWrongOrExpiredSmsCodeWithoutCreatingAccount() {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + "525121233333";
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(key)).thenReturn("9999");
            assertThrows(CaptchaException.class, () -> service.register(registerBody("5121233333", "1234", null)));
            redis.verify(() -> RedisUtils.deleteObject(key), never());

            redis.when(() -> RedisUtils.getCacheObject(key)).thenReturn(null);
            assertThrows(CaptchaExpireException.class, () -> service.register(registerBody("5121233333", "1234", null)));
        }
        verifyNoInteractions(remoteUserService);
    }

    @Test
    void registerPropagatesDuplicatePhoneOrUsernameFailureFromSystem() {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + "525121233333";
        when(remoteUserService.registerUserInfo(any())).thenThrow(new ServiceException("手机号码已存在"));
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(key)).thenReturn("1234");
            ServiceException error = assertThrows(ServiceException.class,
                () -> service.register(registerBody("5121233333", "1234", null)));
            assertEquals("手机号码已存在", error.getMessage());
        }
    }

    @Test
    void bindPhoneRequiresLoginVerifiesCodeAndUpdatesCurrentUserOnly() {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + "525121233333";
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(key)).thenReturn("1234");
            when(remoteUserService.bindUserPhone(7L, "525121233333")).thenReturn(true);
            service.bindPhone(7L, "+52 (512) 123-3333", "1234");
            verify(remoteUserService).bindUserPhone(7L, "525121233333");
            redis.verify(() -> RedisUtils.deleteObject(key));
        }

        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(key)).thenReturn("0000");
            assertThrows(CaptchaException.class, () -> service.bindPhone(7L, "5121233333", "1234"));
        }
        verify(remoteUserService, times(1)).bindUserPhone(any(), any());

        ServiceException anonymous = assertThrows(ServiceException.class,
            () -> service.bindPhone(null, "5121233333", "1234"));
        assertEquals("请先登录", anonymous.getMessage());
    }

    @Test
    void bindPhoneRejectsFailureReturnedBySystemAndKeepsCallerUserId() {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + "525121233333";
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(key)).thenReturn("1234");
            when(remoteUserService.bindUserPhone(7L, "525121233333")).thenReturn(false);
            ServiceException error = assertThrows(ServiceException.class,
                () -> service.bindPhone(7L, "5121233333", "1234"));
            assertEquals("绑定手机号失败", error.getMessage());
        }
    }

    private RegisterBody registerBody(String phoneNumber, String smsCode, String username) {
        RegisterBody body = new RegisterBody();
        body.setClientId("client");
        body.setGrantType("password");
        body.setPhoneNumber(phoneNumber);
        body.setSmsCode(smsCode);
        body.setPassword("secret123");
        body.setUserType("app_user");
        body.setUsername(username);
        return body;
    }
}
