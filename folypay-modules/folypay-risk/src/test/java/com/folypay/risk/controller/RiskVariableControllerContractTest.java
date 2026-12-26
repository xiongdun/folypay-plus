package com.folypay.risk.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
import com.folypay.common.log.annotation.Log;
import com.folypay.risk.service.IRiskVariableService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RiskVariableControllerContractTest {

    private static final List<Class<?>> CONTROLLERS = List.of(RiskVariableController.class, RiskVariableCatalogController.class,
        RiskVariableVersionController.class, RiskVariableLineageController.class,
        RiskVariableSetController.class, RiskVariableSetItemController.class);

    @BeforeAll
    static void initializeSaTokenContext() {
        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
    }

    @Test
    void everyVariableManagementEndpointHasPermissionLogAndOpenApiMetadata() {
        for (Class<?> controller : CONTROLLERS) {
            assertNotNull(controller.getAnnotation(Tag.class));
            assertNotNull(controller.getAnnotation(RequestMapping.class));
            for (Method method : controller.getDeclaredMethods()) {
                SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
                assertNotNull(permission, controller.getSimpleName() + "." + method.getName() + "缺少权限");
                assertTrue(permission.value()[0].startsWith("risk:variable:"));
                assertNotNull(method.getAnnotation(Operation.class));
                if (method.isAnnotationPresent(PostMapping.class) || method.isAnnotationPresent(PutMapping.class)
                    || method.isAnnotationPresent(DeleteMapping.class)) {
                    assertNotNull(method.getAnnotation(Log.class),
                        controller.getSimpleName() + "." + method.getName() + "缺少操作日志");
                }
            }
        }
    }

    @Test
    void invalidAddRequestIsRejectedBeforeService() throws Exception {
        IRiskVariableService service = mock(IRiskVariableService.class);
        MockMvc mockMvc = standalone(new RiskVariableController(service), false);

        mockMvc.perform(post("/variable").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());

        verify(service, never()).insertByBo(any());
    }

    @Test
    void anonymousRequestIsRejectedByProjectSecurityInterceptor() {
        IRiskVariableService service = mock(IRiskVariableService.class);
        MockMvc mockMvc = standalone(new RiskVariableController(service), true);

        Exception exception = assertThrows(Exception.class, () -> mockMvc.perform(get("/variable/list")));

        assertTrue(hasNotLoginCause(exception), exception::toString);
        verify(service, never()).queryPageList(any(), any());
    }

    private static MockMvc standalone(RiskVariableController controller, boolean security) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        var builder = MockMvcBuilders.standaloneSetup(controller).setValidator(validator);
        if (security) {
            builder.addInterceptors(new SaInterceptor());
        }
        return builder.build();
    }

    private static boolean hasNotLoginCause(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof NotLoginException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
