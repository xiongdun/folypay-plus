package com.folypay.risk.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.risk.domain.vo.RiskInsiderAlertDetailVo;
import com.folypay.risk.domain.vo.RiskInsiderAlertVo;
import com.folypay.risk.service.RiskInsiderMonitoringService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("内部勾结预警管理端权限与敏感脱敏控制")
class RiskInsiderControllerSecurityTest {

    @BeforeAll
    static void initializeSaTokenContext() {
        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
    }

    @Test
    void anonymousRequestIsRejectedBeforeService() {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new RiskInsiderController(mock(RiskInsiderMonitoringService.class)))
            .addInterceptors(new SaInterceptor()).build();
        Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(get("/insider/alert/list")));
        assertInstanceOf(NotLoginException.class, rootCause(exception, NotLoginException.class));
    }

    @Test
    void authenticatedUserWithoutInsiderPermissionIsRejected() {
        StpInterface original = SaManager.getStpInterface();
        StpInterface noPermissions = mock(StpInterface.class);
        when(noPermissions.getPermissionList(any(), anyString())).thenReturn(List.of());
        SaManager.setStpInterface(noPermissions);
        try {
            MockMvc mockMvc = authenticatedMvc(mock(RiskInsiderMonitoringService.class));
            Exception listError = assertThrows(Exception.class, () -> mockMvc.perform(get("/insider/alert/list")));
            assertInstanceOf(NotPermissionException.class, rootCause(listError, NotPermissionException.class));
            Exception reviewError = assertThrows(Exception.class, () -> mockMvc.perform(
                post("/insider/alert/1/review").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"result\":\"CONFIRMED\",\"opinion\":\"x\"}")));
            assertInstanceOf(NotPermissionException.class, rootCause(reviewError, NotPermissionException.class));
        } finally {
            SaManager.setStpInterface(original);
        }
    }

    @Test
    void userWithoutSensitivePermissionGetsMaskedSamples() throws Exception {
        StpInterface original = SaManager.getStpInterface();
        StpInterface queryOnly = mock(StpInterface.class);
        when(queryOnly.getPermissionList(any(), anyString())).thenReturn(List.of("risk:insider:query"));
        SaManager.setStpInterface(queryOnly);
        RiskInsiderMonitoringService service = mock(RiskInsiderMonitoringService.class);
        when(service.queryAlertDetail(eq(1L), eq(false))).thenReturn(detail(true, "E***T", "H-masked"));
        try {
            authenticatedMvc(service).perform(get("/insider/alert/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sensitiveMasked").value(true))
                .andExpect(jsonPath("$.data.alert.subjectKey").value("E***T"))
                .andExpect(jsonPath("$.data.samples[0].customerId").value("H-masked"));
            verify(service).queryAlertDetail(1L, false);
        } finally {
            SaManager.setStpInterface(original);
        }
    }

    @Test
    void userWithSensitivePermissionGetsRawSamples() throws Exception {
        StpInterface original = SaManager.getStpInterface();
        StpInterface sensitive = mock(StpInterface.class);
        when(sensitive.getPermissionList(any(), anyString()))
            .thenReturn(List.of("risk:insider:query", "risk:insider:sensitive"));
        SaManager.setStpInterface(sensitive);
        RiskInsiderMonitoringService service = mock(RiskInsiderMonitoringService.class);
        when(service.queryAlertDetail(eq(1L), eq(true))).thenReturn(detail(false, "EMP-1", 999L));
        try {
            authenticatedMvc(service).perform(get("/insider/alert/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sensitiveMasked").value(false))
                .andExpect(jsonPath("$.data.alert.subjectKey").value("EMP-1"))
                .andExpect(jsonPath("$.data.samples[0].customerId").value(999));
            verify(service).queryAlertDetail(1L, true);
        } finally {
            SaManager.setStpInterface(original);
        }
    }

    private MockMvc authenticatedMvc(RiskInsiderMonitoringService service) {
        return MockMvcBuilders.standaloneSetup(new RiskInsiderController(service))
            .addInterceptors(new HandlerInterceptor() {
                @Override
                public boolean preHandle(jakarta.servlet.http.HttpServletRequest request,
                                         jakarta.servlet.http.HttpServletResponse response, Object handler) {
                    StpUtil.login(1001L);
                    return true;
                }
            }, new SaInterceptor()).build();
    }

    private RiskInsiderAlertDetailVo detail(boolean masked, String subjectKey, Object customerId) {
        RiskInsiderAlertVo alert = new RiskInsiderAlertVo();
        alert.setAlertId(1L);
        alert.setSubjectKey(subjectKey);
        RiskInsiderAlertDetailVo detail = new RiskInsiderAlertDetailVo();
        detail.setAlert(alert);
        detail.setSensitiveMasked(masked);
        detail.setComparisonMetrics(Map.of("handledCount", 1));
        detail.setSamples(List.of(Map.of("customerId", customerId, "masked", masked)));
        return detail;
    }

    private Throwable rootCause(Throwable throwable, Class<? extends Throwable> expected) {
        Throwable current = throwable;
        while (current != null && !expected.isInstance(current)) {
            current = current.getCause();
        }
        return current;
    }
}
