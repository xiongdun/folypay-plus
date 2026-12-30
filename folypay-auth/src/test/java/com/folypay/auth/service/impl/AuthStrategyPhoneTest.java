package com.folypay.auth.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.folypay.auth.domain.vo.LoginVo;
import com.folypay.auth.form.PasswordLoginBody;
import com.folypay.auth.form.SmsLoginBody;
import com.folypay.auth.properties.CaptchaProperties;
import com.folypay.auth.service.SysLoginService;
import com.folypay.common.core.enums.LoginType;
import com.folypay.common.core.exception.user.CaptchaException;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.system.api.RemoteUserService;
import com.folypay.system.api.domain.vo.RemoteClientVo;
import com.folypay.system.api.model.LoginUser;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AuthStrategyPhoneTest {

    @BeforeAll
    static void initSpringUtils() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("validator",
            Validation.buildDefaultValidatorFactory().getValidator());
        context.getBeanFactory().registerSingleton("jsonMapper",
            new tools.jackson.databind.json.JsonMapper());
        context.refresh();
        new cn.hutool.extra.spring.SpringUtil().setApplicationContext(context);
    }

    @Test
    void passwordLoginPassesPhoneIdentityToSystemResolverAndKeepsPasswordCheck() {
        RemoteUserService remoteUserService = mock(RemoteUserService.class);
        SysLoginService loginService = mock(SysLoginService.class);
        PasswordAuthStrategy strategy = new PasswordAuthStrategy(new CaptchaProperties() {{
            setEnabled(false);
        }}, loginService);
        ReflectionTestUtils.setField(strategy, "remoteUserService", remoteUserService);

        String phone = "+52 512 123 3333";
        LoginUser user = user("525121233333");
        user.setPassword(cn.hutool.crypto.digest.BCrypt.hashpw("secret123"));
        when(remoteUserService.getUserInfo(phone)).thenReturn(user);
        doAnswer(invocation -> {
            Supplier<Boolean> supplier = invocation.getArgument(2);
            assertFalse(supplier.get());
            return null;
        }).when(loginService).checkLogin(eq(LoginType.PASSWORD), eq(phone), any());

        PasswordLoginBody body = new PasswordLoginBody();
        body.setClientId("client-1");
        body.setGrantType("password");
        body.setUsername(phone);
        body.setPassword("secret123");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::getTokenValue).thenReturn("token-1");
            stp.when(StpUtil::getTokenTimeout).thenReturn(3600L);
            LoginVo result = strategy.login(JsonUtils.toJsonString(body), client());
            assertEquals("token-1", result.getAccessToken());
            verify(remoteUserService).getUserInfo(phone);
            login.verify(() -> LoginHelper.login(eq(user), any()));
        }
    }

    @Test
    void smsLoginResolvesNormalizedPhoneAccountAndValidatesTheCodeTwiceProtected() {
        RemoteUserService remoteUserService = mock(RemoteUserService.class);
        SysLoginService loginService = mock(SysLoginService.class);
        SmsAuthStrategy strategy = new SmsAuthStrategy(loginService);
        ReflectionTestUtils.setField(strategy, "remoteUserService", remoteUserService);

        String phone = "+52 512 123 3333";
        LoginUser user = user("525121233333");
        when(remoteUserService.getUserInfoByPhoneNumber(phone)).thenReturn(user);
        doAnswer(invocation -> {
            Supplier<Boolean> supplier = invocation.getArgument(2);
            assertFalse(supplier.get());
            return null;
        }).when(loginService).checkLogin(eq(LoginType.SMS), eq("525121233333"), any());

        SmsLoginBody body = new SmsLoginBody();
        body.setClientId("client-1");
        body.setGrantType("sms");
        body.setPhoneNumber(phone);
        body.setSmsCode("1234");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::getTokenValue).thenReturn("token-2");
            stp.when(StpUtil::getTokenTimeout).thenReturn(3600L);
            strategy.login(JsonUtils.toJsonString(body), client());
            verify(remoteUserService).getUserInfoByPhoneNumber(phone);
            verify(loginService).validateSmsCode(phone, "1234");
            login.verify(() -> LoginHelper.login(eq(user), any()));
        }
    }

    @Test
    void smsLoginDoesNotCreateSessionWhenCodeIsRejected() {
        RemoteUserService remoteUserService = mock(RemoteUserService.class);
        SysLoginService loginService = mock(SysLoginService.class);
        SmsAuthStrategy strategy = new SmsAuthStrategy(loginService);
        ReflectionTestUtils.setField(strategy, "remoteUserService", remoteUserService);
        String phone = "5121233333";
        LoginUser user = user("525121233333");
        when(remoteUserService.getUserInfoByPhoneNumber(phone)).thenReturn(user);
        doThrow(new CaptchaException()).when(loginService).validateSmsCode(phone, "0000");
        doAnswer(invocation -> {
            Supplier<Boolean> supplier = invocation.getArgument(2);
            supplier.get();
            return null;
        }).when(loginService).checkLogin(eq(LoginType.SMS), eq("525121233333"), any());

        SmsLoginBody body = new SmsLoginBody();
        body.setClientId("client-1");
        body.setGrantType("sms");
        body.setPhoneNumber(phone);
        body.setSmsCode("0000");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            assertThrows(CaptchaException.class, () -> strategy.login(JsonUtils.toJsonString(body), client()));
            login.verifyNoInteractions();
        }
    }

    private LoginUser user(String username) {
        LoginUser user = new LoginUser();
        user.setUserId(7L);
        user.setUsername(username);
        user.setNickname(username);
        user.setUserType("app_user");
        return user;
    }

    private RemoteClientVo client() {
        RemoteClientVo client = new RemoteClientVo();
        client.setClientId("client-1");
        client.setClientKey("app");
        client.setDeviceType("web");
        client.setTimeout(3600L);
        client.setActiveTimeout(600L);
        client.setAccessPath("/");
        client.setIpWhitelist("");
        return client;
    }
}
