package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.log.annotation.Log;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PostloanStrategyAdminSecurityContractTest {

    @Test
    void everyEndpointHasDedicatedPermissionAndEveryWriteIsLogged() {
        for (Method method : PostloanStrategyAdminController.class.getDeclaredMethods()) {
            boolean endpoint = method.isAnnotationPresent(GetMapping.class) || method.isAnnotationPresent(PostMapping.class);
            if (!endpoint) {
                continue;
            }
            SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permission, method.getName());
            assertTrue(java.util.Arrays.stream(permission.value()).allMatch(value -> value.startsWith("risk:postloan:")));
            if (method.isAnnotationPresent(PostMapping.class) && !"preview".equals(method.getName())) {
                assertNotNull(method.getAnnotation(Log.class), method.getName());
            }
        }
    }

    @Test
    void commandObjectsDoNotAcceptActorIdentity() {
        for (Class<?> type : java.util.List.of(com.folypay.risk.domain.bo.PostloanStrategyCreateBo.class,
            com.folypay.risk.domain.bo.PostloanStrategyActionBo.class)) {
            assertFalse(java.util.Arrays.stream(type.getDeclaredFields())
                .anyMatch(field -> field.getName().matches("submittedBy|approvedBy|activatedBy|operator|actor")));
        }
    }
}
