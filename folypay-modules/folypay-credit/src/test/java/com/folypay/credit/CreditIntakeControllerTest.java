package com.folypay.credit;

import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.controller.CreditIntakeController;
import com.folypay.credit.service.ICreditIntakeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 进件REST入口接口测试(成功 + 参数校验失败)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class CreditIntakeControllerTest {

    @Mock
    private ICreditIntakeService intakeService;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new CreditIntakeController(intakeService))
            .setValidator(validator)
            .build();
    }

    @Test
    void testApply_Success() throws Exception {
        when(intakeService.applyCredit(any())).thenReturn(RemoteApplyResult.accepted(1L, "CA1", 100L, false));
        String body = "{\"header\":{\"seqNo\":\"SEQ-1\"},\"applyInfo\":{\"productId\":1,\"applyAmount\":5000},"
            + "\"customerInfo\":{\"documentType\":\"INE\",\"documentNumber\":\"INE123\",\"customerName\":\"Juan\",\"mobile\":\"+52123\"}}";
        mockMvc.perform(post("/intake/apply").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk());
        verify(intakeService).applyCredit(any());
    }

    @Test
    void testApply_ValidationFail() throws Exception {
        // 缺少必填的 customerInfo, 应返回400且不进入受理
        String body = "{\"header\":{\"seqNo\":\"SEQ-1\"},\"applyInfo\":{\"productId\":1,\"applyAmount\":5000}}";
        mockMvc.perform(post("/intake/apply").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest());
        verify(intakeService, never()).applyCredit(any());
    }

}
