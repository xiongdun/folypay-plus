package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.log.annotation.Log;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("策略管理接口权限、日志与OpenAPI契约")
class RiskStrategyControllerContractTest {

    private static final List<Class<?>> CONTROLLERS = List.of(RiskStrategyController.class,
        RiskStrategyVersionController.class, RiskStrategyReleaseController.class, RiskExperimentController.class);

    @Test
    @DisplayName("所有策略管理方法都有显式权限和OpenAPI说明")
    void shouldProtectEveryManagementEndpoint() {
        for (Class<?> controller : CONTROLLERS) {
            assertNotNull(controller.getAnnotation(Tag.class));
            assertNotNull(controller.getAnnotation(RequestMapping.class));
            for (Method method : controller.getDeclaredMethods()) {
                SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
                assertNotNull(permission, controller.getSimpleName() + "." + method.getName() + "缺少权限");
                assertTrue(permission.value()[0].startsWith("risk:strategy:"));
                assertNotNull(method.getAnnotation(Operation.class),
                    controller.getSimpleName() + "." + method.getName() + "缺少OpenAPI说明");
                if (method.isAnnotationPresent(PostMapping.class) || method.isAnnotationPresent(PutMapping.class)
                    || method.isAnnotationPresent(DeleteMapping.class)) {
                    assertNotNull(method.getAnnotation(Log.class),
                        controller.getSimpleName() + "." + method.getName() + "缺少操作日志");
                }
            }
        }
    }
}
