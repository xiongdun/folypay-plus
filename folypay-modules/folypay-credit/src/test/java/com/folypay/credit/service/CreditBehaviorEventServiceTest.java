package com.folypay.credit.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.log.annotation.Log;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.controller.CreditIntakeController;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditBehaviorEvent;
import com.folypay.credit.domain.bo.CreditBehaviorEventBatchBo;
import com.folypay.credit.domain.bo.CreditBehaviorEventItemBo;
import com.folypay.credit.domain.vo.CreditBehaviorEventReceiptVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditBehaviorEventMapper;
import com.folypay.credit.service.impl.CreditBehaviorEventServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Method;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("结构化申请行为事件接收、幂等、授权与保留策略")
class CreditBehaviorEventServiceTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private CreditApplyMapper applyMapper;
    private CreditBehaviorEventMapper eventMapper;
    private ICreditConsentService consentService;
    private CreditBehaviorProperties properties;
    private CreditBehaviorEventServiceImpl service;

    @BeforeEach
    void setUp() {
        applyMapper = mock(CreditApplyMapper.class);
        eventMapper = mock(CreditBehaviorEventMapper.class);
        consentService = mock(ICreditConsentService.class);
        properties = new CreditBehaviorProperties();
        properties.setEventEnabled(true);
        properties.setEventAllowedTypes(new ArrayList<>(List.of(
            "PAGE_ENTER", "PAGE_LEAVE", "FIELD_START", "FIELD_COMPLETE", "FIELD_CHANGE", "COPY_PASTE")));
        properties.setEventBatchSize(50);
        properties.setEventRetentionDays(90);
        properties.setHashKey("env-behavior-hash-key");
        properties.setHashKeyVersion("v1");
        properties.getConsentTypes().put("BEHAVIOR_EVENT", "BEHAVIOR_EVENT");
        service = new CreditBehaviorEventServiceImpl(applyMapper, eventMapper, consentService, properties, jsonMapper);
        CreditApply apply = new CreditApply();
        apply.setApplyId(21L);
        apply.setApplyNo("CA-BE-1");
        apply.setCustomerId(31L);
        when(applyMapper.selectByApplyNo("CA-BE-1")).thenReturn(apply);
        when(eventMapper.insert(any(CreditBehaviorEvent.class))).thenReturn(1);
    }

    @Test
    @DisplayName("完整申请行为序列落库并记录服务端接收时间与脱敏属性")
    void shouldPersistCompleteEventSequenceWithServerTimeAndMaskedAttributes() {
        CreditBehaviorEventBatchBo batch = batch("BATCH-1", "EVT-1", "PAGE_ENTER", "EVT-2", "FIELD_START",
            "EVT-3", "FIELD_CHANGE", "EVT-4", "FIELD_COMPLETE", "EVT-5", "PAGE_LEAVE");
        CreditBehaviorEventItemBo fieldChange = batch.getEvents().get(2);
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("modifyCount", 3);
        attributes.put("durationMs", 1520);
        attributes.put("inputMethod", "pinyin");
        attributes.put("phone", "+525512345678");
        attributes.put("customerName", "Juan Perez");
        attributes.put("nested", Map.of("documentNumber", "INE-998877", "copyCount", 1));
        fieldChange.setAttributes(attributes);

        CreditBehaviorEventReceiptVo receipt = service.ingest("CA-BE-1", batch);

        ArgumentCaptor<CreditBehaviorEvent> captor = ArgumentCaptor.forClass(CreditBehaviorEvent.class);
        verify(eventMapper, org.mockito.Mockito.times(5)).insert(captor.capture());
        List<CreditBehaviorEvent> events = captor.getAllValues();
        assertAll(
            () -> assertTrue(receipt.isAccepted()),
            () -> assertEquals(5, receipt.getReceivedCount()),
            () -> assertEquals(5, receipt.getInsertedCount()),
            () -> assertEquals(0, receipt.getDuplicateCount()),
            () -> assertEquals("BATCH-1", receipt.getBatchNo()),
            () -> assertNotNull(receipt.getReceivedTime()),
            () -> assertEquals(List.of("PAGE_ENTER", "FIELD_START", "FIELD_CHANGE", "FIELD_COMPLETE", "PAGE_LEAVE"),
                events.stream().map(CreditBehaviorEvent::getEventType).toList()),
            () -> assertEquals(List.of("EVT-1", "EVT-2", "EVT-3", "EVT-4", "EVT-5"),
                events.stream().map(CreditBehaviorEvent::getEventNo).toList()),
            () -> assertTrue(events.stream().allMatch(event -> event.getApplyId() == 21L)),
            () -> assertTrue(events.stream().allMatch(event -> event.getCustomerId() == 31L)),
            () -> assertTrue(events.stream().allMatch(event -> "SESSION-1".equals(event.getSessionId()))),
            () -> assertTrue(events.stream().allMatch(event -> "H5".equals(event.getSourcePlatform()))),
            () -> assertTrue(events.stream().allMatch(event -> "2.3.1".equals(event.getSdkVersion()))),
            () -> assertTrue(events.stream().allMatch(event -> event.getReceivedTime() != null
                && !event.getReceivedTime().isBefore(event.getEventTime()))),
            () -> assertEquals(64, events.getFirst().getDeviceIdHash().length()),
            () -> assertEquals(64, events.getFirst().getIpHash().length()),
            () -> assertFalse(events.getFirst().getDeviceIdHash().contains("RAW-DEVICE")),
            () -> assertFalse(events.getFirst().getIpHash().contains("10.20.30.40"))
        );
        String attributesJson = events.get(2).getAttributesJson();
        assertAll(
            () -> assertTrue(attributesJson.contains("\"modifyCount\":3")),
            () -> assertTrue(attributesJson.contains("\"durationMs\":1520")),
            () -> assertTrue(attributesJson.contains("\"inputMethod\":\"pinyin\"")),
            () -> assertTrue(attributesJson.contains("\"phone\":\"******\"")),
            () -> assertTrue(attributesJson.contains("\"customerName\":\"******\"")),
            () -> assertTrue(attributesJson.contains("\"documentNumber\":\"******\"")),
            () -> assertFalse(attributesJson.contains("+525512345678")),
            () -> assertFalse(attributesJson.contains("Juan Perez")),
            () -> assertFalse(attributesJson.contains("INE-998877"))
        );
    }

    @Test
    @DisplayName("重复上传同一行为批次按批次与事件编号去重，不重复累计")
    void shouldDeduplicateDuplicateBatchAndEventNumbers() {
        when(eventMapper.selectEventNosByApplyAndBatch(21L, "BATCH-DUP"))
            .thenReturn(List.of("EVT-D1", "EVT-D2"));
        when(eventMapper.selectByEventNo("EVT-D1")).thenReturn(new CreditBehaviorEvent());
        when(eventMapper.selectByEventNo("EVT-D2")).thenReturn(new CreditBehaviorEvent());
        when(eventMapper.selectByEventNo("EVT-D3")).thenReturn(null);

        CreditBehaviorEventReceiptVo receipt = service.ingest("CA-BE-1",
            batch("BATCH-DUP", "EVT-D1", "PAGE_ENTER", "EVT-D2", "PAGE_LEAVE", "EVT-D3", "FIELD_START"));

        assertAll(
            () -> assertEquals(3, receipt.getReceivedCount()),
            () -> assertEquals(1, receipt.getInsertedCount()),
            () -> assertEquals(2, receipt.getDuplicateCount())
        );
        verify(eventMapper, org.mockito.Mockito.times(1)).insert(any(CreditBehaviorEvent.class));
    }

    @Test
    @DisplayName("批次内重复事件编号也仅落库一次")
    void shouldDeduplicateSameEventNoWithinBatch() {
        CreditBehaviorEventReceiptVo receipt = service.ingest("CA-BE-1",
            batch("BATCH-INNER", "EVT-SAME", "PAGE_ENTER", "EVT-SAME", "PAGE_ENTER"));

        assertEquals(1, receipt.getInsertedCount());
        assertEquals(1, receipt.getDuplicateCount());
        verify(eventMapper, org.mockito.Mockito.times(1)).insert(any(CreditBehaviorEvent.class));
    }

    @Test
    @DisplayName("采集总开关关闭或事件类型未开放时拒绝接收")
    void shouldRejectWhenCollectionDisabledOrTypeNotAllowed() {
        properties.setEventEnabled(false);
        ServiceException disabled = assertThrows(ServiceException.class,
            () -> service.ingest("CA-BE-1", batch("BATCH-OFF", "EVT-OFF", "PAGE_ENTER")));
        assertTrue(disabled.getMessage().contains("未开启"));

        properties.setEventEnabled(true);
        ServiceException notAllowed = assertThrows(ServiceException.class,
            () -> service.ingest("CA-BE-1", batch("BATCH-BAD", "EVT-BAD", "SMS_READ")));
        assertTrue(notAllowed.getMessage().contains("未开放采集"));

        verify(consentService, never()).requireValidConsent(any(), any(), anyString());
        verify(eventMapper, never()).insert(any(CreditBehaviorEvent.class));
    }

    @Test
    @DisplayName("授权无效时拒绝接收且不落库")
    void shouldRejectInvalidConsent() {
        when(consentService.requireValidConsent(9L, 21L, "BEHAVIOR_EVENT"))
            .thenThrow(new ServiceException("授权已撤回"));

        ServiceException exception = assertThrows(ServiceException.class,
            () -> service.ingest("CA-BE-1", batch("BATCH-AUTH", "EVT-AUTH", "PAGE_ENTER")));

        assertTrue(exception.getMessage().contains("授权已撤回"));
        verify(eventMapper, never()).insert(any(CreditBehaviorEvent.class));
    }

    @Test
    @DisplayName("保留期清理按保留天数删除过期行为事件")
    void shouldCleanupEventsBeyondRetention() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 26, 12, 0);
        when(eventMapper.deleteBefore(now.minusDays(90))).thenReturn(4);

        int cleaned = service.cleanupExpired(now);

        assertEquals(4, cleaned);
        verify(eventMapper).deleteBefore(LocalDateTime.of(2026, 9, 27, 12, 0));
    }

    @Test
    @DisplayName("行为事件接收接口不把原始请求参数写入操作日志")
    void shouldNotSaveRawRequestPayloadInOperationLog() throws Exception {
        Method method = CreditIntakeController.class.getMethod("uploadBehaviorEvents", String.class,
            CreditBehaviorEventBatchBo.class);
        Log log = method.getAnnotation(Log.class);
        assertNotNull(log);
        assertFalse(log.isSaveRequestData());
    }

    private CreditBehaviorEventBatchBo batch(String batchNo, String... typePairs) {
        CreditBehaviorEventBatchBo batch = new CreditBehaviorEventBatchBo();
        batch.setBatchNo(batchNo);
        batch.setConsentId(9L);
        batch.setSessionId("SESSION-1");
        batch.setSourcePlatform("H5");
        batch.setSdkVersion("2.3.1");
        batch.setDeviceId("RAW-DEVICE-001");
        batch.setIp("10.20.30.40");
        LocalDateTime base = LocalDateTime.of(2026, 12, 20, 9, 0);
        List<CreditBehaviorEventItemBo> events = new ArrayList<>();
        for (int index = 0; index < typePairs.length; index += 2) {
            CreditBehaviorEventItemBo item = new CreditBehaviorEventItemBo();
            item.setEventNo(typePairs[index]);
            item.setEventType(typePairs[index + 1]);
            item.setPageCode("BASIC_INFO");
            item.setFieldCode(index == 1 ? "MOBILE" : "");
            item.setEventTime(base.plusSeconds(index * 10L));
            item.setClientTime(base.plusSeconds(index * 10L));
            events.add(item);
        }
        batch.setEvents(events);
        return batch;
    }
}
