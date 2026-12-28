package com.folypay.credit.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.domain.RemoteCreditBehaviorEventItemBo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditBehaviorEvent;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditBehaviorEventMapper;
import com.folypay.credit.service.impl.CreditBehaviorEventServiceImpl;
import com.folypay.credit.service.impl.CreditCustomerSignalServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("商城客户设备与行为事件上报归属、授权、开关与幂等")
class CreditCustomerSignalServiceTest {

    private CreditApplyMapper applyMapper;
    private ICreditDeviceSignalService deviceSignalService;
    private ICreditConsentService consentService;
    private CreditBehaviorEventMapper eventMapper;
    private CreditBehaviorProperties behaviorProperties;
    private CreditBehaviorEventServiceImpl behaviorEventService;
    private CreditCustomerSignalServiceImpl service;

    @BeforeEach
    void setUp() {
        applyMapper = mock(CreditApplyMapper.class);
        deviceSignalService = mock(ICreditDeviceSignalService.class);
        consentService = mock(ICreditConsentService.class);
        eventMapper = mock(CreditBehaviorEventMapper.class);
        behaviorProperties = new CreditBehaviorProperties();
        behaviorProperties.setEventEnabled(true);
        behaviorProperties.setEventAllowedTypes(new ArrayList<>(List.of("PAGE_ENTER", "FIELD_CHANGE", "COPY_PASTE")));
        behaviorProperties.setEventBatchSize(50);
        behaviorProperties.setEventRetentionDays(90);
        behaviorProperties.setHashKey("env-behavior-hash-key");
        behaviorProperties.getConsentTypes().put("BEHAVIOR_EVENT", "BEHAVIOR_EVENT");
        behaviorEventService = new CreditBehaviorEventServiceImpl(applyMapper, eventMapper, consentService,
            behaviorProperties, JsonMapper.builder().build());
        service = new CreditCustomerSignalServiceImpl(applyMapper, deviceSignalService, consentService,
            behaviorEventService, behaviorProperties);
    }

    @Test
    @DisplayName("版本化申请设备上报校验归属后保存并返回受理回执")
    void shouldReportDeviceForVersionedOwnedApply() {
        CreditApply apply = apply(21L, "CA-V1", "MP-1", 7L, 100L);
        when(applyMapper.selectOne(any())).thenReturn(apply);
        RemoteCreditDeviceReportBo request = deviceRequest("MP-1", "CA-V1", 7L);
        CreditCustomerDevice saved = new CreditCustomerDevice();
        saved.setMissingReason("");
        when(deviceSignalService.receive(21L, 100L, null, request.getDevice())).thenReturn(saved);

        RemoteCreditDeviceReportResult result = service.reportDevice(request);

        assertAll(
            () -> assertTrue(result.isAccepted()),
            () -> assertEquals("CA-V1", result.getApplyNo()),
            () -> assertEquals("", result.getMissingReason())
        );
        verify(deviceSignalService).receive(21L, 100L, null, request.getDevice());
    }

    @Test
    @DisplayName("旧分期申请设备上报按订单与客户ID回退校验归属")
    void shouldReportDeviceForLegacyOwnedApply() {
        CreditApply legacy = apply(22L, "CA-L1", "MP-2", null, 7L);
        when(applyMapper.selectOne(any())).thenReturn(null, legacy);
        RemoteCreditDeviceReportBo request = deviceRequest("MP-2", "CA-L1", 7L);
        when(deviceSignalService.receive(22L, 7L, null, request.getDevice()))
            .thenReturn(new CreditCustomerDevice());

        RemoteCreditDeviceReportResult result = service.reportDevice(request);

        assertTrue(result.isAccepted());
        assertEquals("CA-L1", result.getApplyNo());
    }

    @Test
    @DisplayName("跨客户或申请号不匹配时拒绝设备与行为上报")
    void shouldRejectCrossCustomerAndMismatchedApply() {
        when(applyMapper.selectOne(any())).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.reportDevice(
            deviceRequest("MP-OTHER", "CA-V1", 8L)));

        CreditApply apply = apply(21L, "CA-V1", "MP-1", 7L, 100L);
        when(applyMapper.selectOne(any())).thenReturn(apply);
        assertThrows(ServiceException.class, () -> service.reportDevice(
            deviceRequest("MP-1", "CA-WRONG", 7L)));

        when(applyMapper.selectOne(any())).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.reportBehaviorEvents(
            behaviorRequest("MP-OTHER", "CA-V1", 8L, "BATCH-X")));
        verify(deviceSignalService, never()).receive(any(), any(), any(), any());
        verify(consentService, never()).requireActiveValidConsent(any(), any());
    }

    @Test
    @DisplayName("行为采集开关关闭时拒绝且不解析授权、不落库")
    void shouldRejectBehaviorWhenCollectionDisabled() {
        behaviorProperties.setEventEnabled(false);
        ServiceException exception = assertThrows(ServiceException.class,
            () -> service.reportBehaviorEvents(behaviorRequest("MP-1", "CA-V1", 7L, "BATCH-OFF")));

        assertTrue(exception.getMessage().contains("未开启"));
        verify(applyMapper, never()).selectOne(any());
        verify(consentService, never()).requireActiveValidConsent(any(), any());
        verify(eventMapper, never()).insert(any(CreditBehaviorEvent.class));
    }

    @Test
    @DisplayName("行为授权缺失或撤回时拒绝且不产生事件记录")
    void shouldRejectBehaviorWhenValidConsentMissing() {
        when(applyMapper.selectOne(any())).thenReturn(apply(21L, "CA-V1", "MP-1", 7L, 100L));
        when(consentService.requireActiveValidConsent(21L, "BEHAVIOR_EVENT"))
            .thenThrow(new ServiceException("授权记录不存在或已撤回"));

        ServiceException exception = assertThrows(ServiceException.class,
            () -> service.reportBehaviorEvents(behaviorRequest("MP-1", "CA-V1", 7L, "BATCH-AUTH")));

        assertTrue(exception.getMessage().contains("撤回"));
        verify(eventMapper, never()).insert(any(CreditBehaviorEvent.class));
    }

    @Test
    @DisplayName("有效授权下解析申请授权并幂等落库行为事件，服务端哈希与脱敏生效")
    void shouldResolveConsentAndPersistEventsIdempotently() {
        CreditApply apply = apply(21L, "CA-V1", "MP-1", 7L, 100L);
        when(applyMapper.selectOne(any())).thenReturn(apply);
        when(applyMapper.selectByApplyNo("CA-V1")).thenReturn(apply);
        CreditCustomerConsent consent = consent(9L);
        when(consentService.requireActiveValidConsent(21L, "BEHAVIOR_EVENT")).thenReturn(consent);
        when(consentService.requireValidConsent(9L, 21L, "BEHAVIOR_EVENT")).thenReturn(consent);
        when(eventMapper.selectEventNosByApplyAndBatch(21L, "BATCH-1")).thenReturn(List.of());
        when(eventMapper.insert(any(CreditBehaviorEvent.class))).thenReturn(1);
        RemoteCreditBehaviorReportBo request = behaviorRequest("MP-1", "CA-V1", 7L, "BATCH-1");
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("phone", "+525512345678");
        attributes.put("modifyCount", 2);
        request.getEvents().getFirst().setAttributes(attributes);

        RemoteCreditBehaviorReceiptVo first = service.reportBehaviorEvents(request);

        ArgumentCaptor<CreditBehaviorEvent> captor = ArgumentCaptor.forClass(CreditBehaviorEvent.class);
        verify(eventMapper, times(1)).insert(captor.capture());
        CreditBehaviorEvent entity = captor.getValue();
        assertAll(
            () -> assertTrue(first.isAccepted()),
            () -> assertEquals(1, first.getInsertedCount()),
            () -> assertEquals("BATCH-1", first.getBatchNo()),
            () -> assertEquals(9L, entity.getConsentId()),
            () -> assertEquals(21L, entity.getApplyId()),
            () -> assertEquals(64, entity.getDeviceIdHash().length()),
            () -> assertFalse(entity.getDeviceIdHash().contains("RAW-DEVICE")),
            () -> assertEquals(64, entity.getIpHash().length()),
            () -> assertFalse(entity.getIpHash().contains("10.20.30.40")),
            () -> assertTrue(entity.getAttributesJson().contains("\"phone\":\"******\"")),
            () -> assertFalse(entity.getAttributesJson().contains("+525512345678"))
        );

        when(eventMapper.selectEventNosByApplyAndBatch(21L, "BATCH-1")).thenReturn(List.of("EVT-1"));
        RemoteCreditBehaviorReceiptVo duplicate = service.reportBehaviorEvents(request);

        assertAll(
            () -> assertTrue(duplicate.isAccepted()),
            () -> assertEquals(0, duplicate.getInsertedCount()),
            () -> assertEquals(1, duplicate.getDuplicateCount())
        );
        verify(eventMapper, times(1)).insert(any(CreditBehaviorEvent.class));
    }

    private CreditApply apply(Long applyId, String applyNo, String orderNo, Long mallUserId, Long customerId) {
        CreditApply apply = new CreditApply();
        apply.setApplyId(applyId);
        apply.setApplyNo(applyNo);
        apply.setMallOrderNo(orderNo);
        apply.setMallUserId(mallUserId);
        apply.setCustomerId(customerId);
        return apply;
    }

    private CreditCustomerConsent consent(Long id) {
        CreditCustomerConsent consent = new CreditCustomerConsent();
        consent.setId(id);
        consent.setApplyId(21L);
        consent.setConsentType("BEHAVIOR_EVENT");
        consent.setConsentMethod("EXPRESS");
        consent.setEvidence("consent-evidence");
        return consent;
    }

    private RemoteCreditDeviceReportBo deviceRequest(String orderNo, String applyNo, Long customerUserId) {
        RemoteCreditDeviceReportBo request = new RemoteCreditDeviceReportBo();
        request.setMallOrderNo(orderNo);
        request.setCreditApplyNo(applyNo);
        request.setCustomerUserId(customerUserId);
        DeviceInfo device = new DeviceInfo();
        device.setDeviceId("RAW-DEVICE");
        device.setCaptureSource("H5");
        request.setDevice(device);
        return request;
    }

    private RemoteCreditBehaviorReportBo behaviorRequest(String orderNo, String applyNo, Long customerUserId,
                                                         String batchNo) {
        RemoteCreditBehaviorReportBo request = new RemoteCreditBehaviorReportBo();
        request.setMallOrderNo(orderNo);
        request.setCreditApplyNo(applyNo);
        request.setCustomerUserId(customerUserId);
        request.setBatchNo(batchNo);
        request.setSessionId("SESSION-1");
        request.setSourcePlatform("H5");
        request.setSdkVersion("h5-1.0");
        request.setDeviceId("RAW-DEVICE");
        request.setIp("10.20.30.40");
        RemoteCreditBehaviorEventItemBo item = new RemoteCreditBehaviorEventItemBo();
        item.setEventNo("EVT-1");
        item.setEventType("PAGE_ENTER");
        item.setPageCode("credit_form");
        item.setEventTime(LocalDateTime.of(2026, 12, 27, 10, 0));
        request.setEvents(new ArrayList<>(List.of(item)));
        return request;
    }
}
