package com.folypay.risk.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.risk.service.AssetQualityMetricsService;
import com.folypay.risk.service.BatchReplayService;
import com.folypay.risk.service.ExternalCostAccountingService;
import com.folypay.risk.service.RiskContributionAnalysisService;
import com.folypay.risk.service.RiskFunnelDashboardService;
import com.folypay.risk.service.RiskMetricDefinitionService;
import org.junit.jupiter.api.BeforeAll;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class RiskOperationsControllerSecurityTest {

    @BeforeAll
    static void initializeSaTokenContext() {
        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
    }

    @Test
    void anonymousDashboardRequestIsRejected() {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller())
            .addInterceptors(new SaInterceptor()).build();
        Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(get("/operations/funnel")));
        assertInstanceOf(NotLoginException.class, rootCause(exception, NotLoginException.class));
    }

    @Test
    void authenticatedUserWithoutPermissionIsRejectedForSummaryAndMetricCreate() {
        StpInterface original = SaManager.getStpInterface();
        StpInterface noPermissions = mock(StpInterface.class);
        when(noPermissions.getPermissionList(any(), anyString())).thenReturn(List.of());
        SaManager.setStpInterface(noPermissions);
        try {
            MockMvc mockMvc = authenticatedMvc();
            Exception summary = assertThrows(Exception.class,
                () -> mockMvc.perform(get("/operations/funnel")));
            assertInstanceOf(NotPermissionException.class, rootCause(summary, NotPermissionException.class));
            Exception create = assertThrows(Exception.class, () -> mockMvc.perform(post("/operations/metric-definitions")
                .contentType(MediaType.APPLICATION_JSON).content("{\"metricCode\":\"FPD7\"}")));
            assertInstanceOf(NotPermissionException.class, rootCause(create, NotPermissionException.class));
        } finally {
            SaManager.setStpInterface(original);
        }
    }

    private RiskOperationsController controller() {
        return new RiskOperationsController(mock(RiskFunnelDashboardService.class),
            mock(RiskMetricDefinitionService.class), mock(AssetQualityMetricsService.class),
            mock(RiskContributionAnalysisService.class), mock(BatchReplayService.class),
            mock(ExternalCostAccountingService.class));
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
