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

@DisplayName("模型、样本、Y定义及调用证据管理接口权限契约")
class RiskModelControllerContractTest {

    private static final List<Class<?>> CONTROLLERS = List.of(RiskModelController.class,
        RiskModelVersionController.class, RiskModelValidationController.class, RiskYDefController.class,
        RiskSampleController.class, RiskSampleLabelController.class, RiskDecisionModelController.class,
        ModelChallengerController.class, ModelExplanationController.class);

    @Test
    @DisplayName("全部管理端点具有模型权限、OpenAPI说明及写操作日志")
    void shouldProtectEveryModelAndSampleEndpoint() {
        for (Class<?> controller : CONTROLLERS) {
            assertNotNull(controller.getAnnotation(Tag.class));
            assertNotNull(controller.getAnnotation(RequestMapping.class));
            for (Method method : controller.getDeclaredMethods()) {
                SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
                assertNotNull(permission, controller.getSimpleName() + "." + method.getName() + "缺少权限");
                assertTrue(permission.value()[0].startsWith("risk:model:"));
                assertNotNull(method.getAnnotation(Operation.class));
                if (method.isAnnotationPresent(PostMapping.class) || method.isAnnotationPresent(PutMapping.class)
                    || method.isAnnotationPresent(DeleteMapping.class)) {
                    assertNotNull(method.getAnnotation(Log.class),
                        controller.getSimpleName() + "." + method.getName() + "缺少操作日志");
                }
            }
        }
    }
}
