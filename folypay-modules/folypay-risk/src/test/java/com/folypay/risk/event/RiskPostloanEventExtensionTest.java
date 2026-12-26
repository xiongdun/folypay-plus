package com.folypay.risk.event;

import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.bo.RiskEventBo;
import com.folypay.risk.mapper.RiskBehaviorViewMapper;
import com.folypay.risk.mapper.RiskEventMapper;
import com.folypay.risk.service.IRiskEventService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiskPostloanEventExtensionTest {

    @Mock
    private IRiskEventService eventService;
    @Mock
    private RiskEventInboundService inboundService;
    @Mock
    private RiskEventMapper eventMapper;
    @Mock
    private RiskBehaviorViewMapper behaviorMapper;

    private final JsonMapper jsonMapper = new JsonMapper();

    @Test
    void shouldAcceptExtendedEventTypesIdempotentlyAndKeepOccurredAndAvailableTimes() {
        when(eventService.queryByEventId(any())).thenReturn(null);
        RiskEventApplicationService application = new RiskEventApplicationService(
            eventService, jsonMapper, inboundService);
        List<String> types = List.of("EARLY_REPAY", "PARTIAL_REPAY", "LOAN_EXTENSION", "COLLECTION_RESULT",
            "PROMISE_CREATED", "PROMISE_KEPT", "PROMISE_BROKEN", "LOST_CONTACT", "COMPLAINT", "CONTACT_CHANGED");
        List<RemoteRiskEventBo> events = types.stream().map(type -> remoteEvent("EXT-" + type, type,
            LocalDateTime.of(2026, 12, 15, 10, 0), Map.of("remainingAmount", "500.00"))).toList();

        List<RemoteRiskEventReceipt> receipts = application.ingestBatch(events);

        assertAll(
            () -> assertEquals(types.size(), receipts.size()),
            () -> assertTrue(receipts.stream().allMatch(r -> "ACCEPTED".equals(r.getStatus()))),
            () -> verify(inboundService, times(types.size())).accept(any())
        );
        ArgumentCaptor<RiskEventBo> captor = ArgumentCaptor.forClass(RiskEventBo.class);
        verify(inboundService, atLeastOnce()).accept(captor.capture());
        RiskEventBo saved = captor.getAllValues().getFirst();
        assertAll(
            () -> assertEquals(LocalDateTime.of(2026, 12, 15, 10, 0), saved.getOccurredTime()),
            () -> assertNotNull(saved.getReceivedTime()),
            () -> assertNotNull(saved.getAvailableTime()),
            () -> assertNotNull(saved.getPayloadHash())
        );

        when(eventService.queryByEventId("EXT-EARLY_REPAY")).thenReturn(new RiskEvent());
        List<RemoteRiskEventReceipt> duplicate = application.ingestBatch(List.of(events.getFirst()));
        assertEquals("DUPLICATE", duplicate.getFirst().getStatus());
        assertTrue(duplicate.getFirst().getDuplicated());
        verify(inboundService, times(types.size())).accept(any());
    }

    @Test
    void shouldRecalculateLateExtendedEventsForAffectedViewAndKeepReceiveReason() {
        LocalDateTime t0 = LocalDateTime.of(2026, 12, 10, 10, 0);
        RiskEvent disbursed = event("E1", "LOAN_DISBURSED", t0, Map.of("principal", "1000.00"));
        RiskEvent latePartial = event("E2", "PARTIAL_REPAY", t0.plusHours(1),
            Map.of("repaidAmount", "200.00", "remainingAmount", "800.00"));
        latePartial.setLateFlag("Y");
        latePartial.setReceivedTime(LocalDateTime.of(2026, 12, 16, 9, 0));
        RiskEvent early = event("E3", "EARLY_REPAY", t0.plusHours(2),
            Map.of("repaidAmount", "800.00", "remainingAmount", "0.00", "overdue", false));
        RiskEvent extension = event("E4", "LOAN_EXTENSION", t0.plusHours(3), Map.of("overdue", false));
        RiskEvent contactChanged = event("E5", "CONTACT_CHANGED", t0.plusHours(4), Map.of());
        RiskEvent lost = event("E6", "LOST_CONTACT", t0.plusHours(5), Map.of());
        RiskEvent complaint = event("E7", "COMPLAINT", t0.plusHours(6), Map.of());

        RiskBehaviorView existingLatest = new RiskBehaviorView();
        existingLatest.setBehaviorId(99L);
        existingLatest.setLoanContractId(9L);
        existingLatest.setAsOfTime(complaint.getOccurredTime());
        when(eventMapper.selectList(any())).thenReturn(
            List.of(disbursed, latePartial),
            List.of(disbursed, latePartial, early, extension, contactChanged, lost, complaint));
        when(eventMapper.selectOne(any())).thenReturn(complaint);
        when(behaviorMapper.selectOne(any())).thenReturn(null, existingLatest);
        when(behaviorMapper.selectList(any())).thenReturn(List.of(existingLatest));

        RiskBehaviorViewService service = new RiskBehaviorViewService(eventMapper, behaviorMapper, jsonMapper);
        RiskBehaviorView result = service.recalculate(latePartial);

        assertAll(
            () -> assertEquals(complaint.getOccurredTime(), result.getAsOfTime()),
            () -> assertEquals(7, result.getEventCount()),
            () -> assertEquals(1, result.getPartialRepaymentCount()),
            () -> assertEquals(1, result.getExtensionCount()),
            () -> assertEquals(1, result.getLostContactCount()),
            () -> assertEquals(1, result.getComplaintCount()),
            () -> assertEquals(1, result.getContactChangeCount()),
            () -> assertEquals("N", result.getCurrentOverdueFlag()),
            () -> assertEquals("1000.00", result.getRepaidAmount().toPlainString()),
            () -> assertEquals("0.00", result.getRemainingAmount().toPlainString()),
            () -> assertTrue(result.getRecalcReason().contains("E2")),
            () -> assertTrue(result.getRecalcReason().contains("接收时间")),
            () -> verify(behaviorMapper).updateById(existingLatest),
            () -> verify(behaviorMapper).insert(any(RiskBehaviorView.class))
        );
    }

    private RemoteRiskEventBo remoteEvent(String id, String type, LocalDateTime occurredAt,
                                          Map<String, Object> snapshot) {
        RemoteRiskEventBo payload = new RemoteRiskEventBo();
        payload.setEventId(id);
        payload.setEventType(type);
        payload.setSceneCode("POSTLOAN");
        payload.setBizType("TEST");
        payload.setBizId(1L);
        payload.setCustomerId(10L);
        payload.setLoanContractId(9L);
        payload.setOccurredAt(occurredAt);
        payload.setSchemaVersion("1.0");
        payload.setContextSnapshot(snapshot);
        return payload;
    }

    private RiskEvent event(String id, String type, LocalDateTime occurredAt, Map<String, Object> snapshot) {
        RemoteRiskEventBo payload = remoteEvent(id, type, occurredAt, snapshot);
        RiskEvent event = new RiskEvent();
        event.setEventId(id);
        event.setEventType(type);
        event.setCustomerId(10L);
        event.setLoanContractId(9L);
        event.setOccurredTime(occurredAt);
        event.setReceivedTime(LocalDateTime.of(2026, 12, 15, 10, 0));
        event.setPayloadData(jsonMapper.writeValueAsString(payload));
        return event;
    }
}
