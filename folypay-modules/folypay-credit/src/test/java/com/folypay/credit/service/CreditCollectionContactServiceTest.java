package com.folypay.credit.service;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.config.properties.CreditCollectionProperties;
import com.folypay.credit.domain.CreditCollectionContactConsent;
import com.folypay.credit.domain.CreditCollectionContactTask;
import com.folypay.credit.domain.bo.CollectionContactTaskBo;
import com.folypay.credit.mapper.CreditCollectionContactConsentMapper;
import com.folypay.credit.mapper.CreditCollectionContactTaskMapper;
import com.folypay.credit.service.CollectionContactGateway.SendReceipt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("催收自动触达时段、频次、授权与真实回执")
class CreditCollectionContactServiceTest {

    private final CreditCollectionContactTaskMapper taskMapper = mock(CreditCollectionContactTaskMapper.class);
    private final CreditCollectionContactConsentMapper consentMapper = mock(CreditCollectionContactConsentMapper.class);
    private final CollectionContactGateway gateway = mock(CollectionContactGateway.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final CreditCollectionProperties properties = new CreditCollectionProperties();
    private CreditCollectionContactService service;

    @BeforeEach
    void setUp() {
        properties.setEnabled(true);
        properties.setContactWindowStart(8);
        properties.setContactWindowEnd(20);
        properties.setMaxContactAttemptsPerPeriod(3);
        properties.setContactPeriodDays(7);
        properties.setContactTimezone("America/Mexico_City");
        properties.setContactHolidays(List.of("2026-12-25"));
        service = new CreditCollectionContactService(taskMapper, consentMapper, properties, jsonMapper);
        ReflectionTestUtils.setField(service, "gateway", gateway);
        lenient().when(taskMapper.insert(any(CreditCollectionContactTask.class))).thenReturn(1);
        lenient().when(taskMapper.updateById(any(CreditCollectionContactTask.class))).thenReturn(1);
        lenient().when(taskMapper.selectByRequestNo(anyString())).thenReturn(null);
        lenient().when(taskMapper.countAttemptsSince(any(), anyString(), any())).thenReturn(0L);
        lenient().when(consentMapper.selectLatest(any(), anyString(), anyString())).thenReturn(granted());
    }

    @Test
    @DisplayName("禁止时段延迟到下一允许时段，不调用渠道且保存脱敏号码")
    void shouldDelayOutsideWindowAndMaskRecipient() {
        AtomicReference<CreditCollectionContactTask> saved = new AtomicReference<>();
        when(taskMapper.insert(any(CreditCollectionContactTask.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        CollectionContactTaskBo bo = task("REQ-DELAY", "2026-12-26T22:30:00");

        CreditCollectionContactTask task = service.submit(bo);

        assertAll(
            () -> assertEquals("DELAYED", task.getTaskStatus()),
            () -> assertEquals("OUTSIDE_CONTACT_WINDOW", task.getDelayReason()),
            () -> assertEquals(LocalDateTime.of(2026, 12, 27, 8, 0), task.getScheduledTime()),
            () -> assertEquals(EncryptUtils.encryptBySha256("+5215551234567"), task.getRecipientHash()),
            () -> assertEquals("***4567", task.getRecipientMasked()),
            () -> assertEquals("+5215551234567", task.getRecipientValue()),
            () -> assertFalse(task.getPayloadJson().contains("5215551234567")),
            () -> assertTrue(task.getPayloadJson().contains("***4567"))
        );
        verify(gateway, org.mockito.Mockito.never()).send(any());
        when(taskMapper.selectByRequestNo("REQ-DELAY")).thenReturn(saved.get());
        CreditCollectionContactTask duplicate = service.submit(bo);
        assertEquals(saved.get().getTaskId(), duplicate.getTaskId());
        verify(taskMapper, times(1)).insert(any(CreditCollectionContactTask.class));
    }

    @Test
    @DisplayName("节假日禁止触达延迟到下一工作日，缺少授权或退订时停止")
    void shouldDelayOnHolidayAndStopWhenConsentMissingOrOptOut() {
        CollectionContactTaskBo holiday = task("REQ-HOLIDAY", "2026-12-25T10:00:00");
        CreditCollectionContactTask holidayTask = service.submit(holiday);
        assertAll(
            () -> assertEquals("DELAYED", holidayTask.getTaskStatus()),
            () -> assertEquals("HOLIDAY", holidayTask.getDelayReason()),
            () -> assertEquals(LocalDateTime.of(2026, 12, 26, 8, 0), holidayTask.getScheduledTime())
        );

        when(taskMapper.selectByRequestNo("REQ-NO-CONSENT")).thenReturn(null);
        when(consentMapper.selectLatest(any(), eq("SMS"), anyString())).thenReturn(null);
        CreditCollectionContactTask noConsent = service.submit(task("REQ-NO-CONSENT", "2026-12-26T10:00:00"));
        assertEquals("STOPPED", noConsent.getTaskStatus());
        assertEquals("NO_CONSENT", noConsent.getStopReason());

        when(taskMapper.selectByRequestNo("REQ-OPT-OUT")).thenReturn(null);
        CreditCollectionContactConsent optOut = granted();
        optOut.setConsentStatus("OPT_OUT");
        when(consentMapper.selectLatest(any(), eq("SMS"), anyString())).thenReturn(optOut);
        CreditCollectionContactTask stopped = service.submit(task("REQ-OPT-OUT", "2026-12-26T10:00:00"));
        assertEquals("STOPPED", stopped.getTaskStatus());
        assertEquals("CONSENT_OPT_OUT", stopped.getStopReason());
        verify(gateway, org.mockito.Mockito.never()).send(any());
    }

    @Test
    @DisplayName("频次达到上限停止自动触达且不调用渠道")
    void shouldStopWhenFrequencyLimitReached() {
        when(taskMapper.selectByRequestNo("REQ-FREQ")).thenReturn(null);
        when(taskMapper.countAttemptsSince(eq(11L), anyString(), any())).thenReturn(3L);

        CreditCollectionContactTask task = service.submit(task("REQ-FREQ", "2026-12-26T10:00:00"));

        assertEquals("STOPPED", task.getTaskStatus());
        assertEquals("FREQUENCY_LIMIT", task.getStopReason());
        verify(gateway, org.mockito.Mockito.never()).send(any());
    }

    @Test
    @DisplayName("渠道结果未知不伪造成功，恢复时按原请求号查询且不重复发送")
    void shouldKeepUnknownResultAndRecoverBySameRequestNoWithoutResend() {
        AtomicReference<CreditCollectionContactTask> saved = new AtomicReference<>();
        when(taskMapper.selectByRequestNo("REQ-UNKNOWN")).thenReturn(null);
        when(taskMapper.insert(any(CreditCollectionContactTask.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        when(taskMapper.selectById(any())).thenAnswer(invocation -> saved.get());
        when(taskMapper.selectDue(any(), anyInt())).thenReturn(List.of());
        CreditCollectionContactTask submitted = service.submit(task("REQ-UNKNOWN", "2026-12-26T10:00:00"));
        assertTrue(java.util.Set.of("PENDING", "SCHEDULED").contains(submitted.getTaskStatus()));
        when(taskMapper.selectDue(any(), anyInt())).thenReturn(List.of(submitted));
        when(gateway.send(any())).thenReturn(new SendReceipt("REQ-UNKNOWN", "UNKNOWN", "msg-pending",
            "PROCESSING", "accepted", LocalDateTime.of(2026, 12, 26, 10, 1)));

        List<CreditCollectionContactTask> processed = service.dispatchDue(
            LocalDateTime.of(2026, 12, 26, 10, 5), 10);

        CreditCollectionContactTask unknown = processed.getFirst();
        assertAll(
            () -> assertEquals("UNKNOWN", unknown.getTaskStatus()),
            () -> assertEquals("UNKNOWN", unknown.getReceiptStatus()),
            () -> assertNotEquals("SENT", unknown.getTaskStatus()),
            () -> assertEquals(1, unknown.getAttemptCount()),
            () -> assertEquals("REQ-UNKNOWN", unknown.getExternalRequestNo()),
            () -> assertFalse("SEND_RESULT_UNKNOWN".equals(unknown.getStopReason()))
        );
        verify(gateway, times(1)).send(any());

        CreditCollectionContactTask retried = service.dispatchTask(unknown.getTaskId(),
            LocalDateTime.of(2026, 12, 26, 10, 6));
        assertEquals("UNKNOWN", retried.getTaskStatus());
        verify(gateway, times(1)).send(any());

        when(taskMapper.selectUnknown(anyInt())).thenReturn(List.of(unknown));
        when(gateway.query("REQ-UNKNOWN")).thenReturn(new SendReceipt("REQ-UNKNOWN", "DELIVERED", "msg-1",
            "OK", "delivered", LocalDateTime.of(2026, 12, 26, 10, 7)));
        List<CreditCollectionContactTask> recovered = service.recoverUnknown(10);

        assertAll(
            () -> assertEquals("SENT", recovered.getFirst().getTaskStatus()),
            () -> assertEquals("DELIVERED", recovered.getFirst().getReceiptStatus()),
            () -> assertEquals("msg-1", recovered.getFirst().getExternalMessageId())
        );
        verify(gateway, times(1)).send(any());
        verify(gateway, times(1)).query("REQ-UNKNOWN");
    }

    @Test
    @DisplayName("回执请求号不一致或网关缺失时不展示成功")
    void shouldNotTreatMismatchedReceiptOrMissingGatewayAsSuccess() {
        AtomicReference<CreditCollectionContactTask> saved = new AtomicReference<>();
        when(taskMapper.selectByRequestNo("REQ-MISMATCH")).thenReturn(null);
        when(taskMapper.insert(any(CreditCollectionContactTask.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        when(taskMapper.selectById(any())).thenAnswer(invocation -> saved.get());
        CreditCollectionContactTask submitted = service.submit(task("REQ-MISMATCH", "2026-12-26T10:00:00"));
        when(taskMapper.selectDue(any(), anyInt())).thenReturn(List.of(submitted));
        when(gateway.send(any())).thenReturn(new SendReceipt("OTHER-REQUEST", "DELIVERED", "msg-x",
            "OK", "delivered", LocalDateTime.now()));

        CreditCollectionContactTask mismatch = service.dispatchDue(
            LocalDateTime.of(2026, 12, 26, 10, 5), 10).getFirst();

        assertEquals("UNKNOWN", mismatch.getTaskStatus());
        assertEquals("RECEIPT_REQUEST_MISMATCH", mismatch.getStopReason());

        ReflectionTestUtils.setField(service, "gateway", null);
        when(taskMapper.insert(any(CreditCollectionContactTask.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        when(taskMapper.selectByRequestNo("REQ-NO-GATEWAY")).thenReturn(null);
        when(taskMapper.selectById(any())).thenAnswer(invocation -> saved.get());
        CreditCollectionContactTask noGateway = service.submit(task("REQ-NO-GATEWAY", "2026-12-26T10:00:00"));
        when(taskMapper.selectDue(any(), anyInt())).thenReturn(List.of(noGateway));
        CreditCollectionContactTask noGatewayResult = service.dispatchDue(
            LocalDateTime.of(2026, 12, 26, 10, 5), 10).getFirst();
        assertEquals("UNKNOWN", noGatewayResult.getTaskStatus());
        assertEquals("CHANNEL_GATEWAY_NOT_CONFIGURED", noGatewayResult.getStopReason());
    }

    private CollectionContactTaskBo task(String requestNo, String scheduled) {
        CollectionContactTaskBo bo = new CollectionContactTaskBo();
        bo.setRequestNo(requestNo);
        bo.setCaseId(100L);
        bo.setLoanContractId(200L);
        bo.setCustomerId(11L);
        bo.setChannel("SMS");
        bo.setRecipient("+5215551234567");
        bo.setTemplateCode("COLLECTION_REMINDER");
        bo.setContent("请及时处理逾期欠款");
        bo.setScheduledTime(LocalDateTime.parse(scheduled));
        return bo;
    }

    private CreditCollectionContactConsent granted() {
        CreditCollectionContactConsent consent = new CreditCollectionContactConsent();
        consent.setConsentId(1L);
        consent.setCustomerId(11L);
        consent.setChannel("SMS");
        consent.setConsentStatus("GRANTED");
        consent.setEffectiveTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        return consent;
    }
}
