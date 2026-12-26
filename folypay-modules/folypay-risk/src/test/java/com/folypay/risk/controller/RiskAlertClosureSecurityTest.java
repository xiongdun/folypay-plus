package com.folypay.risk.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.risk.service.RiskAlertClosureService;
import com.folypay.risk.service.RiskAlertService;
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

@DisplayName("风险告警闭环权限控制")
class RiskAlertClosureSecurityTest {

    @BeforeAll
    static void initializeSaTokenContext() {
        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
    }

    @Test
    void anonymousRequestIsRejectedBeforeService() {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller())
            .addInterceptors(new SaInterceptor()).build();
        Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(
            post("/alert/99/closure/confirm").contentType(MediaType.APPLICATION_JSON)
                .content("{\"category\":\"FRAUD\"}")));
        assertInstanceOf(NotLoginException.class, rootCause(exception, NotLoginException.class));
    }

    @Test
    void authenticatedUserWithoutClosurePermissionIsRejected() {
        StpInterface original = SaManager.getStpInterface();
        StpInterface noPermissions = mock(StpInterface.class);
        when(noPermissions.getPermissionList(any(), anyString())).thenReturn(List.of());
        SaManager.setStpInterface(noPermissions);
        try {
            MockMvc mockMvc = authenticatedMvc();
            Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(
                post("/alert/99/closure/review").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"conclusion\":\"ok\"}")));
            assertInstanceOf(NotPermissionException.class, rootCause(exception, NotPermissionException.class));
        } finally {
            SaManager.setStpInterface(original);
        }
    }

    private RiskAlertController controller() {
        return new RiskAlertController(mock(RiskAlertService.class), mock(RiskAlertClosureService.class));
    }

    private MockMvc authenticatedMvc() {
        return MockMvcBuilders.standaloneSetup(controller())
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
