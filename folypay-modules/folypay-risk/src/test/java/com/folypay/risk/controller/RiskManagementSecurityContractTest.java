package com.folypay.risk.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.common.log.annotation.Log;
import com.folypay.risk.service.IRiskListEntryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.servlet.HandlerInterceptor;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** 全部 risk 管理端点的离线安全契约，不包含唯一探活接口。 */
class RiskManagementSecurityContractTest {

    private static final List<Class<?>> CONTROLLERS = List.of(
        RiskDecisionController.class, RiskDecisionModelController.class, RiskExperimentController.class,
        RiskModelController.class, RiskModelValidationController.class, RiskModelVersionController.class,
        RiskReviewController.class, RiskSampleController.class, RiskSampleLabelController.class,
        RiskStrategyController.class, RiskStrategyReleaseController.class, RiskStrategyVersionController.class,
        RiskVariableController.class, RiskVariableCatalogController.class, RiskVariableLineageController.class, RiskVariableSetController.class,
        RiskVariableSetItemController.class, RiskVariableVersionController.class, RiskYDefController.class,
        RiskAlertController.class, RiskListEntryController.class, RiskListMonitorController.class,
        RiskListDimensionController.class, RiskListLifecycleController.class, ModelChallengerController.class,
        RiskOutboxController.class, RiskInsiderController.class, FraudFeedbackController.class,
        RiskOperationsController.class, RiskProvisioningController.class);

    @BeforeAll
    static void initializeSaTokenContext() {
        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
    }

    @Test
    void everyBusinessEndpointHasAuthenticationPermissionOpenApiAndWriteAudit() {
        for (Class<?> controller : CONTROLLERS) {
            assertNotNull(controller.getAnnotation(Tag.class), controller.getSimpleName() + "缺少OpenAPI分组");
            for (Method method : controller.getDeclaredMethods()) {
                if (!isEndpoint(method)) {
                    continue;
                }
                SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
                assertNotNull(permission, controller.getSimpleName() + "." + method.getName() + "缺少认证权限");
                assertTrue(permission.value()[0].startsWith("risk:"));
                assertNotNull(method.getAnnotation(Operation.class),
                    controller.getSimpleName() + "." + method.getName() + "缺少OpenAPI");
                if (method.isAnnotationPresent(PostMapping.class) || method.isAnnotationPresent(PutMapping.class)
                    || method.isAnnotationPresent(DeleteMapping.class)) {
                    assertNotNull(method.getAnnotation(Log.class),
                        controller.getSimpleName() + "." + method.getName() + "缺少写操作日志");
                }
            }
        }
    }

    @Test
    void anonymousListRequestIsRejectedBeforeService() {
        Exception exception = assertThrows(Exception.class, () -> mockMvc().perform(get("/list/list")));
        assertInstanceOf(NotLoginException.class, rootCause(exception, NotLoginException.class));
    }

    @Test
    void authenticatedUserWithoutListPermissionIsRejected() {
        StpInterface original = SaManager.getStpInterface();
        StpInterface noPermissions = mock(StpInterface.class);
        when(noPermissions.getPermissionList(any(), anyString())).thenReturn(List.of());
        SaManager.setStpInterface(noPermissions);
        try {
            MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                    new RiskListEntryController(mock(IRiskListEntryService.class)))
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(jakarta.servlet.http.HttpServletRequest request,
                                             jakarta.servlet.http.HttpServletResponse response, Object handler) {
                        StpUtil.login(1001L);
                        return true;
                    }
                }, new SaInterceptor()).build();
            Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(get("/list/list")));
            assertInstanceOf(NotPermissionException.class, rootCause(exception, NotPermissionException.class),
                () -> "实际异常:" + exception);
        } finally {
            SaManager.setStpInterface(original);
        }
    }

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(new RiskListEntryController(mock(IRiskListEntryService.class)))
            .addInterceptors(new SaInterceptor()).build();
    }

    private boolean isEndpoint(Method method) {
        return method.isAnnotationPresent(GetMapping.class) || method.isAnnotationPresent(PostMapping.class)
            || method.isAnnotationPresent(PutMapping.class) || method.isAnnotationPresent(DeleteMapping.class);
    }

    private Throwable rootCause(Throwable throwable, Class<? extends Throwable> expected) {
        Throwable current = throwable;
        while (current != null && !expected.isInstance(current)) {
            current = current.getCause();
        }
        return current;
    }
}
