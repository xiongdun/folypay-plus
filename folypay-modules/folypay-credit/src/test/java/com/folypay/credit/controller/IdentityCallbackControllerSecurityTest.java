package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.folypay.credit.domain.CreditIdentityCallbackEvent;
import com.folypay.credit.service.IdentityCallbackService;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 回跳入口只公开一个精确GET路由且匿名可达；缺少必需参数时在进入业务前拒绝。 */
class IdentityCallbackControllerSecurityTest {

    @Test
    void onlyExactAnonymousGetRouteIsExposedAndMissingParametersAreRejectedBeforeService() throws Exception {
        IdentityCallbackService service = mock(IdentityCallbackService.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new IdentityCallbackController(service)).build();
        mvc.perform(get("/integration/identity/kynect/return").param("biz_num", "V1"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/integration/identity/kynect/return/extra").param("biz_num", "V1")
            .param("request_id", "R1")).andExpect(status().isNotFound());
        verifyNoInteractions(service);

        CreditIdentityCallbackEvent accepted = new CreditIdentityCallbackEvent();
        accepted.setStatus("PROCESSED");
        when(service.acceptKynectReturn("V1", "R1")).thenReturn(accepted);
        mvc.perform(get("/integration/identity/kynect/return").param("biz_num", "V1")
                .param("request_id", "R1"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.status").value("PROCESSED"));
        verify(service).acceptKynectReturn("V1", "R1");
    }

    @Test
    void routeAnnotationsDeclareExactPrefixAndAnonymousBusinessVerification() throws Exception {
        RequestMapping root = IdentityCallbackController.class.getAnnotation(RequestMapping.class);
        assertArrayEquals(new String[]{"/integration/identity/kynect"}, root.value());
        Method method = IdentityCallbackController.class.getMethod("returnFromKynect", String.class, String.class);
        assertNotNull(method.getAnnotation(SaIgnore.class));
        GetMapping mapping = method.getAnnotation(GetMapping.class);
        assertNotNull(mapping);
        assertArrayEquals(new String[]{"/return"}, mapping.value());
    }
}
