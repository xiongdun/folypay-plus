package com.folypay.risk.event;

import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.bo.RiskEventBo;
import com.folypay.risk.mapper.RiskBehaviorViewMapper;
import com.folypay.risk.mapper.RiskEventMapper;
import com.folypay.risk.service.IRiskEventService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 乱序事件行为时点聚合与晚到标记测试。 */
@ExtendWith(MockitoExtension.class)
class RiskBehaviorViewServiceTest {

    @Mock
    private RiskEventMapper eventMapper;
    @Mock
    private RiskBehaviorViewMapper behaviorMapper;
    @Mock
    private IRiskEventService eventService;
    @Spy
    private JsonMapper jsonMapper = new JsonMapper();
    @InjectMocks
    private RiskBehaviorViewService behaviorService;

    @Test
    void shouldAggregateOutOfOrderEventsWithoutDoubleCounting() {
        LocalDateTime overdueTime = LocalDateTime.of(2026, 12, 15, 10, 0);
        LocalDateTime repayTime = overdueTime.plusDays(1);
        RiskEvent overdue = event("E1", "OVERDUE", overdueTime, Map.of("overdueDays", 3));
        RiskEvent repay = event("E2", "REPAY_VERIFIED", repayTime,
            Map.of("verifiedAmount", "100.00", "overdue", false));
        when(eventMapper.selectList(any())).thenReturn(List.of(overdue, repay));
        when(behaviorMapper.selectOne(any())).thenReturn(null);

        RiskBehaviorView view = behaviorService.rebuild(9L, repayTime, "晚到重算");

        assertAll(
            () -> assertEquals(2, view.getEventCount()),
            () -> assertEquals(1, view.getOverdueCount()),
            () -> assertEquals(1, view.getRepaymentCount()),
            () -> assertEquals("N", view.getCurrentOverdueFlag()),
            () -> assertEquals("100.00", view.getRepaidAmount().toPlainString()),
            () -> assertEquals("920.00", view.getBehaviorScore().toPlainString()),
            () -> assertEquals("E1,E2", view.getSourceEventIds())
        );
        when(behaviorMapper.selectOne(any())).thenReturn(view);
        RiskBehaviorView rebuilt = behaviorService.rebuild(9L, repayTime, "重复补偿重算");
        assertEquals(2, rebuilt.getEventCount());
        assertEquals(1, rebuilt.getOverdueCount());
    }

    @Test
    void shouldReflectPromiseBrokenAndKeptInBehaviorScoreAndRecognizeStructuredLostContact() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 15, 10, 0);
        RiskEvent overdue = event("E1", "OVERDUE", base, Map.of("overdueDays", 3));
        RiskEvent broken = event("E2", "PROMISE_BROKEN", base.plusDays(1),
            Map.of("promiseId", 700L, "promiseAmount", "300.00"));
        when(eventMapper.selectList(any())).thenReturn(List.of(overdue, broken));
        when(behaviorMapper.selectOne(any())).thenReturn(null);

        RiskBehaviorView brokenView = behaviorService.rebuild(9L, base.plusDays(1), "破诺重算");

        assertAll(
            () -> assertEquals("720.00", brokenView.getBehaviorScore().toPlainString()),
            () -> assertEquals(1, brokenView.getOverdueCount())
        );

        RiskEvent repay = event("E3", "REPAY_VERIFIED", base.plusDays(2),
            Map.of("verifiedAmount", "100.00", "overdue", false));
        RiskEvent kept = event("E4", "PROMISE_KEPT", base.plusDays(2),
            Map.of("promiseId", 700L, "repaidAmount", "300.00"));
        when(eventMapper.selectList(any())).thenReturn(List.of(overdue, broken, repay, kept));
        when(behaviorMapper.selectOne(any())).thenReturn(null);
        RiskBehaviorView keptView = behaviorService.rebuild(9L, base.plusDays(2), "兑现重算");

        assertEquals("855.00", keptView.getBehaviorScore().toPlainString());

        RiskEvent lost = event("E5", "COLLECTION_RESULT", base.plusDays(3),
            Map.of("structuredResult", "LOST_CONTACT", "structuredPayload", "{\"lostContactFlag\":\"Y\"}"));
        when(eventMapper.selectList(any())).thenReturn(List.of(overdue, lost));
        when(behaviorMapper.selectOne(any())).thenReturn(null);
        RiskBehaviorView lostView = behaviorService.rebuild(9L, base.plusDays(3), "失联重算");

        assertEquals(1, lostView.getLostContactCount());
    }

    @Test
    void shouldMarkLateEventAndKeepRecalculationBasis() {
        RiskEventMapper inboundEventMapper = mock(RiskEventMapper.class);
        RiskBehaviorViewService behavior = mock(RiskBehaviorViewService.class);
        RiskPostloanService postloan = mock(RiskPostloanService.class);
        RiskEvent latest = event("E2", "REPAY_VERIFIED", LocalDateTime.of(2026, 12, 16, 10, 0), Map.of());
        when(inboundEventMapper.selectOne(any())).thenReturn(latest);
        when(eventService.insertByBo(any())).thenAnswer(invocation -> {
            RiskEventBo bo = invocation.getArgument(0);
            RiskEvent event = new RiskEvent();
            org.springframework.beans.BeanUtils.copyProperties(bo, event);
            return event;
        });
        when(behavior.recalculate(any())).thenReturn(new RiskBehaviorView());
        RiskEventInboundService inbound = new RiskEventInboundService(eventService, inboundEventMapper, behavior, postloan);
        RiskEventBo bo = new RiskEventBo();
        bo.setEventId("E1");
        bo.setEventType("OVERDUE");
        bo.setLoanContractId(9L);
        bo.setCustomerId(10L);
        bo.setOccurredTime(LocalDateTime.of(2026, 12, 15, 10, 0));

        RiskEvent saved = inbound.accept(bo);

        assertEquals("Y", saved.getLateFlag());
        assertEquals("Y", saved.getRecalcFlag());
        assertTrue(saved.getRecalcReason().contains("E2"));
        assertEquals("SUCCESS", saved.getProcessStatus());
        verify(behavior).recalculate(saved);
        verify(postloan).evaluate(eq(saved), any());
    }

    private RiskEvent event(String id, String type, LocalDateTime occurredAt, Map<String, Object> snapshot) {
        RemoteRiskEventBo payload = new RemoteRiskEventBo();
        payload.setEventId(id);
        payload.setEventType(type);
        payload.setCustomerId(10L);
        payload.setLoanContractId(9L);
        payload.setOccurredAt(occurredAt);
        payload.setContextSnapshot(snapshot);
        RiskEvent event = new RiskEvent();
        event.setEventId(id);
        event.setEventType(type);
        event.setCustomerId(10L);
        event.setLoanContractId(9L);
        event.setOccurredTime(occurredAt);
        event.setReceivedTime(LocalDateTime.now());
        event.setPayloadData(jsonMapper.writeValueAsString(payload));
        return event;
    }
}
