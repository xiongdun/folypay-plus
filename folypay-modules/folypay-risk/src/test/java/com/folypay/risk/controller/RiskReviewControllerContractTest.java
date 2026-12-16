package com.folypay.risk.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.risk.service.IRiskDecisionService;
import com.folypay.risk.service.IRiskReviewService;
import com.folypay.risk.service.IRiskReviewTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RiskReviewControllerContractTest {

    @BeforeAll
    static void initializeSaTokenContext() {
        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
    }

    @Test
    void everyManagementEndpointHasPermissionLogRepeatProtectionAndOpenApi() {
        assertNotNull(RiskReviewController.class.getAnnotation(Tag.class));
        for (Method method : RiskReviewController.class.getDeclaredMethods()) {
            if (!Modifier.isPublic(method.getModifiers())) {
                continue;
            }
            SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permission, method.getName() + "缺少权限");
            assertTrue(permission.value()[0].startsWith("risk:review:"));
            assertNotNull(method.getAnnotation(Operation.class), method.getName() + "缺少OpenAPI");
            if (method.isAnnotationPresent(PostMapping.class) || method.isAnnotationPresent(PutMapping.class)) {
                assertNotNull(method.getAnnotation(Log.class), method.getName() + "缺少操作日志");
                assertNotNull(method.getAnnotation(RepeatSubmit.class), method.getName() + "缺少防重");
            }
        }
    }

    @Test
    void invalidReviewSubmissionIsRejectedBeforeService() throws Exception {
        MockMvc mockMvc = standalone(false);
        mockMvc.perform(post("/review/1/submit").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void anonymousQueueRequestIsRejected() {
        MockMvc mockMvc = standalone(true);
        Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(get("/review/list")));
        Throwable current = exception;
        while (current != null && !(current instanceof NotLoginException)) {
            current = current.getCause();
        }
        assertTrue(current instanceof NotLoginException);
    }

    private MockMvc standalone(boolean security) {
        RiskReviewController controller = new RiskReviewController(mock(IRiskReviewTaskService.class),
            mock(IRiskReviewService.class), mock(IRiskDecisionService.class));
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        var builder = MockMvcBuilders.standaloneSetup(controller).setValidator(validator);
        if (security) {
            builder.addInterceptors(new SaInterceptor());
        }
        return builder.build();
    }
}
