package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUpload;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUploadResult;
import com.folypay.credit.controller.CreditIntakeController;
import com.folypay.credit.service.ICreditBehaviorService;
import com.folypay.credit.service.ICreditIntakeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 进件REST入口接口测试(进件成功/参数校验失败; 行为数据上传成功/缺少授权/开关关闭)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class CreditIntakeControllerTest {

    private static final String CONTACTS = "[{\"phone\":\"+525500000001\"}]";

    @Mock
    private ICreditIntakeService intakeService;
    @Mock
    private ICreditBehaviorService behaviorService;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new CreditIntakeController(intakeService, behaviorService))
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

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "contacts.json", "application/json",
            CONTACTS.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void testUploadBehavior_Success() throws Exception {
        RemoteBehaviorUploadResult result = new RemoteBehaviorUploadResult();
        result.setRecordCount(1);
        when(behaviorService.upload(any())).thenReturn(result);
        mockMvc.perform(multipart("/intake/apply/CA1/behavior")
                .file(file())
                .param("behaviorType", "CONTACT_BOOK")
                .param("consentId", "9"))
            .andExpect(status().isOk());
        ArgumentCaptor<RemoteBehaviorUpload> captor = ArgumentCaptor.forClass(RemoteBehaviorUpload.class);
        verify(behaviorService).upload(captor.capture());
        assertEquals("CA1", captor.getValue().getApplyNo());
        assertEquals("CONTACT_BOOK", captor.getValue().getBehaviorType());
        assertEquals(9L, captor.getValue().getConsentId());
        assertEquals("contacts.json", captor.getValue().getFileName());
        assertArrayEquals(CONTACTS.getBytes(StandardCharsets.UTF_8), captor.getValue().getData());
    }

    @Test
    void testUploadBehavior_MissingConsent() {
        // 授权无效时受理服务拒绝, 异常向上抛出
        when(behaviorService.upload(any())).thenThrow(new ServiceException("授权记录不存在或不属于本次申请"));
        assertThrows(Exception.class, () -> mockMvc.perform(multipart("/intake/apply/CA1/behavior")
            .file(file()).param("behaviorType", "CONTACT_BOOK").param("consentId", "9")));
        verify(behaviorService).upload(any());
    }

    @Test
    void testUploadBehavior_SwitchOff() {
        when(behaviorService.upload(any())).thenThrow(new ServiceException("该数据类型未开放采集:通讯录"));
        assertThrows(Exception.class, () -> mockMvc.perform(multipart("/intake/apply/CA1/behavior")
            .file(file()).param("behaviorType", "CONTACT_BOOK").param("consentId", "9")));
        verify(behaviorService).upload(any());
    }

    @Test
    void testUploadBehavior_MissingConsentIdParam() throws Exception {
        // 未携带授权记录ID: 请求不合法, 不进入受理
        mockMvc.perform(multipart("/intake/apply/CA1/behavior")
                .file(file()).param("behaviorType", "CONTACT_BOOK"))
            .andExpect(status().isBadRequest());
        verify(behaviorService, never()).upload(any());
    }

}
