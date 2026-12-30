package com.folypay.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.auth.form.PhoneBindBody;
import com.folypay.auth.form.RegisterBody;
import com.folypay.auth.service.SysLoginService;
import com.folypay.common.core.domain.R;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.resource.api.RemoteMessageService;
import com.folypay.system.api.RemoteClientService;
import com.folypay.system.api.RemoteConfigService;
import com.folypay.system.api.RemoteSocialService;
import com.folypay.common.social.config.properties.SocialProperties;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.StaticApplicationContext;

import java.lang.reflect.Method;
import java.util.concurrent.ScheduledExecutorService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenControllerTest {

    @BeforeAll
    static void initSpringUtils() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("validator",
            Validation.buildDefaultValidatorFactory().getValidator());
        context.refresh();
        new cn.hutool.extra.spring.SpringUtil().setApplicationContext(context);
    }

    @Mock private SocialProperties socialProperties;
    @Mock private SysLoginService sysLoginService;
    @Mock private ScheduledExecutorService scheduledExecutorService;
    @Mock private RemoteConfigService remoteConfigService;
    @Mock private RemoteClientService remoteClientService;
    @Mock private RemoteSocialService remoteSocialService;
    @Mock private RemoteMessageService remoteMessageService;

    private TokenController controller;

    @BeforeEach
    void setUp() {
        controller = new TokenController(socialProperties, sysLoginService, scheduledExecutorService,
            remoteConfigService, remoteClientService, remoteSocialService, remoteMessageService);
    }

    @Test
    void registrationClosedIsRejectedBeforeServiceCall() {
        when(remoteConfigService.selectRegisterEnabled()).thenReturn(false);
        RegisterBody body = new RegisterBody();
        body.setClientId("client");
        body.setGrantType("password");
        body.setPhoneNumber("5121233333");
        body.setSmsCode("1234");
        body.setPassword("secret123");
        R<Void> result = controller.register(body);
        assertNotEquals(200, result.getCode());
        assertTrue(result.getMsg().contains("没有开启注册功能"));
        verifyNoInteractions(sysLoginService);
    }

    @Test
    void phoneEndpointsRequireLoginAndBindUpdatesCurrentUser() {
        Method status = assertDoesNotThrow(() -> TokenController.class.getMethod("phoneStatus"));
        Method bind = assertDoesNotThrow(() -> TokenController.class.getMethod("bindPhone", PhoneBindBody.class));
        assertNotNull(status.getAnnotation(SaCheckLogin.class));
        assertNotNull(bind.getAnnotation(SaCheckLogin.class));

        PhoneBindBody body = new PhoneBindBody();
        body.setPhoneNumber("+52 512 123 3333");
        body.setSmsCode("1234");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            R<Void> result = controller.bindPhone(body);
            assertEquals(200, result.getCode());
            verify(sysLoginService).bindPhone(7L, "+52 512 123 3333", "1234");
        }

        when(sysLoginService.selectBoundPhone(7L)).thenReturn("525121233333");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            TokenController.PhoneBindingVo statusVo = controller.phoneStatus().getData();
            assertTrue(statusVo.bound());
            assertEquals("****3333", statusVo.maskedPhone());
        }
    }
}
