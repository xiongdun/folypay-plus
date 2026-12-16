package com.folypay.risk.event;

import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.bo.RiskEventBo;
import com.folypay.risk.mapper.RiskEventMapper;
import com.folypay.risk.service.IRiskEventService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 风险事件空批次、逐项参数回执及事件编号去重测试。
 */
@DisplayName("风险事件批量接收")
class RiskEventApplicationServiceTest {

    private final InMemoryEventService eventService = new InMemoryEventService();
    private final RiskEventApplicationService application = new RiskEventApplicationService(
        eventService, JsonMapper.builder().build(), new RiskEventInboundService(eventService,
        org.mockito.Mockito.mock(RiskEventMapper.class), org.mockito.Mockito.mock(RiskBehaviorViewService.class),
        org.mockito.Mockito.mock(RiskPostloanService.class)));

    @Test
    @DisplayName("null 和空集合均返回空回执且不访问持久化")
    void shouldReturnEmptyReceiptsForEmptyBatch() {
        assertTrue(application.ingestBatch(null).isEmpty());
        assertTrue(application.ingestBatch(List.of()).isEmpty());
        assertEquals(0, eventService.reads.get());
        assertEquals(0, eventService.events.size());
    }

    @Test
    @DisplayName("参数错误逐项拒绝，重复事件返回 DUPLICATE 且只保存一次")
    void shouldReturnItemReceiptsForInvalidAcceptedAndDuplicateEvents() {
        RemoteRiskEventBo valid = event("EVENT-1");
        RemoteRiskEventBo invalid = event("EVENT-INVALID");
        invalid.setOccurredAt(null);
        RemoteRiskEventBo existing = event("EVENT-EXISTING");
        application.ingestBatch(List.of(existing));

        List<RemoteRiskEventReceipt> receipts = application.ingestBatch(
            java.util.Arrays.asList(valid, invalid, existing, valid, null));
        List<RemoteRiskEventReceipt> repeated = application.ingestBatch(List.of(valid));

        assertAll(
            () -> assertEquals(5, receipts.size()),
            () -> assertEquals("ACCEPTED", receipts.get(0).getStatus()),
            () -> assertEquals("REJECTED", receipts.get(1).getStatus()),
            () -> assertTrue(receipts.get(1).getMessage().contains("发生时间")),
            () -> assertEquals("DUPLICATE", receipts.get(2).getStatus()),
            () -> assertTrue(receipts.get(2).getDuplicated()),
            () -> assertEquals("DUPLICATE", receipts.get(3).getStatus()),
            () -> assertEquals("REJECTED", receipts.get(4).getStatus()),
            () -> assertEquals(2, eventService.events.size()),
            () -> assertEquals("DUPLICATE", repeated.getFirst().getStatus()),
            () -> assertFalse(repeated.getFirst().getMessage().isBlank())
        );
        RiskEventBo stored = eventService.events.get("EVENT-1");
        assertAll(
            () -> assertEquals("SUCCESS", stored.getProcessStatus()),
            () -> assertNotNull(stored.getPayloadHash()),
            () -> assertTrue(stored.getPayloadData().contains("EVENT-1")),
            () -> assertNotNull(stored.getReceivedTime())
        );
    }

    private RemoteRiskEventBo event(String eventId) {
        RemoteRiskEventBo event = new RemoteRiskEventBo();
        event.setEventId(eventId);
        event.setEventType("REPAY_VERIFIED");
        event.setSceneCode("POSTLOAN");
        event.setBizType("REPAY");
        event.setBizId(1001L);
        event.setCustomerId(2001L);
        event.setLoanContractId(3001L);
        event.setOccurredAt(LocalDateTime.of(2026, 12, 15, 12, 0));
        event.setSchemaVersion("1.0");
        event.setContextSnapshot(new java.util.LinkedHashMap<>(Map.of("amount", "99.00")));
        return event;
    }

    private static class InMemoryEventService implements IRiskEventService {
        private final Map<String, RiskEventBo> events = new ConcurrentHashMap<>();
        private final java.util.concurrent.atomic.AtomicInteger reads = new java.util.concurrent.atomic.AtomicInteger();

        @Override
        public RiskEvent queryByEventId(String eventId) {
            reads.incrementAndGet();
            return events.containsKey(eventId) ? new RiskEvent() : null;
        }

        @Override
        public RiskEvent insertByBo(RiskEventBo bo) {
            if (events.putIfAbsent(bo.getEventId(), bo) != null) {
                throw new DuplicateKeyException("uk_risk_event_event_id");
            }
            RiskEvent event = new RiskEvent();
            org.springframework.beans.BeanUtils.copyProperties(bo, event);
            return event;
        }
    }
}
