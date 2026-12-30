package com.folypay.risk.event;

import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.mapper.RiskAlertMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 贷后预警生成、升级、降级与关闭测试。 */
@ExtendWith(MockitoExtension.class)
class RiskPostloanServiceTest {

    @Mock
    private RiskAlertMapper alertMapper;
    @Mock
    private RiskActionApplicationService actionService;
    @Mock
    private RiskCollectionEffectService effectService;

    private RiskPostloanService service;

    @BeforeEach
    void setup() {
        service = new RiskPostloanService(alertMapper, actionService, effectService,
            new PostloanStrategy(), new JsonMapper());
        lenient().when(alertMapper.updateById(any(RiskAlert.class))).thenReturn(1);
        lenient().when(alertMapper.insert(any(RiskAlert.class))).thenReturn(1);
    }

    @Test
    void shouldOpenOverdueAlertAndCloseAfterRepayment() {
        RiskEvent overdue = event("E1", "OVERDUE", Map.of("overdueDays", 5));
        when(alertMapper.selectOne(any())).thenReturn(null);
        when(alertMapper.selectById(any())).thenReturn(null);

        RiskAlert opened = service.evaluate(overdue, behavior("Y", "800"));
        assertEquals("OPEN", opened.getAlertStatus());
        assertEquals("POSTLOAN_V1", opened.getStrategyVersion());
        verify(actionService, atLeastOnce()).create(any(), eq(overdue), any(), any(), any(), any());

        when(alertMapper.selectOne(any())).thenReturn(opened);
        RiskEvent repayment = event("E2", "REPAY_VERIFIED", Map.of("overdue", false));
        RiskAlert closed = service.evaluate(repayment, behavior("N", "920"));

        assertEquals("CLOSED", closed.getAlertStatus());
        assertEquals("OPEN", closed.getPreviousStatus());
        assertNotNull(closed.getClosedTime());
        assertTrue(closed.getStatusHistory().contains("E2"));
        assertTrue(closed.getEvidenceData().contains("behaviorAsOfTime"));
    }

    @Test
    void shouldEscalateOnLostContactAndDowngradeOnPromise() {
        RiskAlert existing = new RiskAlert();
        existing.setAlertId(7L);
        existing.setAlertNo("AL7");
        existing.setAlertLevel("LOW");
        existing.setAlertStatus("OPEN");
        existing.setLevelHistory("[]");
        existing.setStatusHistory("[]");
        when(alertMapper.selectOne(any())).thenReturn(existing);

        RiskAlert escalated = service.evaluate(event("E3", "COLLECTION_RESULT",
            Map.of("collectionResult", "LOST_CONTACT")), behavior("Y", "700"));
        assertEquals("CRITICAL", escalated.getAlertLevel());
        assertEquals("ESCALATED", escalated.getAlertStatus());
        verify(effectService).record(any());

        RiskAlert downgraded = service.evaluate(event("E4", "COLLECTION_RESULT",
            Map.of("collectionResult", "PROMISE_PAY", "promiseDate", "2026-12-20T00:00:00")),
            behavior("Y", "800"));
        assertEquals("HIGH", downgraded.getAlertLevel());
        assertEquals("DOWNGRADED", downgraded.getAlertStatus());
        verify(effectService, times(2)).record(any());
    }

    @Test
    void shouldAppendHistoryWhenExistingAlertHistoryIsNull() {
        RiskAlert existing = new RiskAlert();
        existing.setAlertId(8L);
        existing.setAlertNo("AL8");
        existing.setAlertLevel("LOW");
        existing.setAlertStatus("OPEN");
        when(alertMapper.selectOne(any())).thenReturn(existing);

        RiskAlert escalated = service.evaluate(event("E5", "COLLECTION_RESULT",
            Map.of("collectionResult", "LOST_CONTACT")), behavior("Y", "700"));

        assertNotNull(escalated.getLevelHistory());
        assertTrue(escalated.getStatusHistory().contains("E5"));
    }

    private RiskEvent event(String id, String type, Map<String, Object> snapshot) {
        RemoteRiskEventBo payload = new RemoteRiskEventBo();
        payload.setEventId(id);
        payload.setEventType(type);
        payload.setContextSnapshot(snapshot);
        RiskEvent event = new RiskEvent();
        event.setEventId(id);
        event.setEventType(type);
        event.setCustomerId(11L);
        event.setLoanContractId(22L);
        event.setOccurredTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        event.setReceivedTime(LocalDateTime.now());
        event.setLateFlag("N");
        event.setPayloadData(new JsonMapper().writeValueAsString(payload));
        return event;
    }

    private RiskBehaviorView behavior(String overdue, String score) {
        RiskBehaviorView behavior = new RiskBehaviorView();
        behavior.setCurrentOverdueFlag(overdue);
        behavior.setBehaviorScore(new BigDecimal(score));
        behavior.setAsOfTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        behavior.setSourceEventIds("E1");
        return behavior;
    }
}
