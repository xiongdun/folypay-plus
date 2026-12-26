package com.folypay.risk.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.risk.service.FraudFeedbackService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@DisplayName("欺诈确认回流权限控制")
class FraudFeedbackControllerSecurityTest {

    @BeforeAll
    static void initializeSaTokenContext() {
        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
    }

    @Test
    void anonymousRequestIsRejectedBeforeService() {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new FraudFeedbackController(mock(FraudFeedbackService.class)))
            .addInterceptors(new SaInterceptor()).build();
        Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(post("/fraud/feedback/confirm")
            .contentType(MediaType.APPLICATION_JSON).content("{\"decisionId\":1001}")));
        assertInstanceOf(NotLoginException.class, rootCause(exception, NotLoginException.class));
    }

    @Test
    void authenticatedUserWithoutFraudConfirmPermissionIsRejected() {
        StpInterface original = SaManager.getStpInterface();
        StpInterface noPermissions = mock(StpInterface.class);
        when(noPermissions.getPermissionList(any(), anyString())).thenReturn(List.of());
        SaManager.setStpInterface(noPermissions);
        try {
            MockMvc mockMvc = authenticatedMvc();
            Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(
                post("/fraud/feedback/confirm").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"decisionId\":1001}")));
            assertInstanceOf(NotPermissionException.class, rootCause(exception, NotPermissionException.class));
        } finally {
            SaManager.setStpInterface(original);
        }
    }

    private MockMvc authenticatedMvc() {
        return MockMvcBuilders.standaloneSetup(new FraudFeedbackController(mock(FraudFeedbackService.class)))
            .addInterceptors(new HandlerInterceptor() {
                @Override
                public boolean preHandle(jakarta.servlet.http.HttpServletRequest request,
                                         jakarta.servlet.http.HttpServletResponse response, Object handler) {
                    StpUtil.login(1001L);
                    return true;
                }
            }, new SaInterceptor()).build();
    }

    private Throwable rootCause(Throwable throwable, Class<? extends Throwable> expected) {
        Throwable current = throwable;
        while (current != null && !expected.isInstance(current)) {
            current = current.getCause();
        }
        return current;
    }
}
