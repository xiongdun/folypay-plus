package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.folypay.credit.core.payment.PaymentCallbackOutcome;
import com.folypay.credit.service.IPaymentCallbackService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 支付回调只暴露精确 POST 路径，允许匿名进入但必须由业务服务验签拒绝无效报文。 */
class PaymentCallbackControllerSecurityTest {

    @Test
    void exactCallbackPathIsAnonymousButInvalidSignatureOutcomeIsPassedThrough() throws Exception {
        IPaymentCallbackService service = mock(IPaymentCallbackService.class);
        when(service.acceptCashier(any(byte[].class), anyMap()))
            .thenReturn(new PaymentCallbackOutcome(401, Map.of("accepted", false,
                "errorCode", "CALLBACK_SIGNATURE_INVALID")));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new PaymentCallbackController(service)).build();
        mvc.perform(post("/integration/payment/cashier/callback")
                .contentType(MediaType.APPLICATION_JSON).content("{\"tampered\":true}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.accepted").value(false))
            .andExpect(jsonPath("$.errorCode").value("CALLBACK_SIGNATURE_INVALID"));
        mvc.perform(post("/integration/payment/cashier/callback/other")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isNotFound());
        mvc.perform(post("/integration/payment/cashier/other")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isNotFound());
        assertTrue(PaymentCallbackController.class.getMethod("callback", byte[].class, Map.class)
            .isAnnotationPresent(SaIgnore.class));
    }
}
