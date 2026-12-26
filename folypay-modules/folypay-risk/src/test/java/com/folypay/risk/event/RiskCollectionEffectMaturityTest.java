package com.folypay.risk.event;

import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskCollectionOutcome;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.vo.CollectionEffectSummaryVo;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
import com.folypay.risk.mapper.RiskPostloanSampleMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiskCollectionEffectMaturityTest {

    @Mock
    private RiskAlertMapper alertMapper;
    @Mock
    private RiskActionMapper actionMapper;
    @Mock
    private RiskPostloanSampleMapper sampleMapper;
    @Mock
    private RiskCollectionOutcomeMapper outcomeMapper;
    @Spy
    private JsonMapper jsonMapper = new JsonMapper();
    @InjectMocks
    private RiskCollectionEffectService service;

    @Test
    void shouldCreateObservingOutcomeWithObservationWindowForExtendedEvent() {
        RiskAlert alert = new RiskAlert();
        alert.setAlertId(7L);
        alert.setAlertNo("AL7");
        alert.setStrategyVersion("POSTLOAN_V2");
        alert.setRiskScore(new BigDecimal("720.00"));
        RiskAction action = new RiskAction();
        action.setActionId(8L);
        when(alertMapper.selectById(7L)).thenReturn(alert);
        when(actionMapper.selectOne(any())).thenReturn(action);
        when(outcomeMapper.selectOne(any())).thenReturn(null);
        LocalDateTime occurred = LocalDateTime.of(2026, 12, 15, 12, 0);
        RiskEvent event = event("E-LOST", "LOST_CONTACT", occurred, Map.of(
            "riskAlertId", 7L, "recoveredAmount", "120.00", "overdueAmount", "1000.00",
            "postRiskScore", "560.00"));

        List<RiskCollectionOutcome> outcomes = service.record(event);

        RiskCollectionOutcome outcome = outcomes.getFirst();
        assertAll(
            () -> assertEquals("LOST_CONTACT", outcome.getCollectionResult()),
            () -> assertEquals("OBSERVING", outcome.getMaturityStatus()),
            () -> assertEquals(occurred.plusDays(30), outcome.getObservationEndTime()),
            () -> assertEquals(new BigDecimal("720.00"), outcome.getPreRiskScore()),
            () -> assertEquals(new BigDecimal("560.00"), outcome.getPostRiskScore()),
            () -> assertEquals(new BigDecimal("120.00"), outcome.getRecoveredAmount()),
            () -> assertEquals(new BigDecimal("1000.00"), outcome.getOverdueAmount()),
            () -> verify(outcomeMapper).insert(outcome),
            () -> verify(actionMapper).updateById(argThat((RiskAction updated) ->
                updated.getEffectObservationEnd().equals(occurred.plusDays(30))))
        );
    }

    @Test
    void shouldMatureDueOutcomesAndKeepImmatureOutcomesObserving() {
        LocalDateTime now = LocalDateTime.of(2027, 1, 20, 0, 0);
        RiskCollectionOutcome outcome = new RiskCollectionOutcome();
        outcome.setOutcomeId(1L);
        outcome.setActionId(8L);
        outcome.setMaturityStatus("OBSERVING");
        outcome.setObservationEndTime(LocalDateTime.of(2027, 1, 14, 0, 0));
        RiskAction action = new RiskAction();
        action.setActionId(8L);
        action.setEffectStatus("OBSERVING");
        when(outcomeMapper.selectList(any())).thenReturn(List.of(outcome));
        when(actionMapper.selectById(8L)).thenReturn(action);

        List<RiskCollectionOutcome> matured = service.evaluateMaturity(now);

        assertAll(
            () -> assertEquals(1, matured.size()),
            () -> assertEquals("MATURED", outcome.getMaturityStatus()),
            () -> assertEquals(now, outcome.getMaturedTime()),
            () -> verify(outcomeMapper).updateById(outcome),
            () -> verify(actionMapper).updateById(argThat((RiskAction updated) ->
                "MATURED".equals(updated.getEffectStatus())))
        );

        LocalDateTime base = LocalDateTime.of(2026, 12, 15, 12, 0);
        RiskCollectionOutcome observing = outcomeOf(1L, "PROMISE_KEPT", "OBSERVING", base.plusDays(30),
            "700.00", "500.00", "300.00", "1000.00");
        RiskCollectionOutcome second = outcomeOf(2L, "PROMISE_BROKEN", "OBSERVING", base.plusDays(30),
            "700.00", "650.00", "100.00", "500.00");
        when(outcomeMapper.selectList(any())).thenReturn(List.of(observing, second));

        List<CollectionEffectSummaryVo> immature = service.queryEffectSummary("POSTLOAN_V2", "APP", "PRIME",
            base.plusDays(10));
        CollectionEffectSummaryVo immatureVo = immature.getFirst();
        assertAll(
            () -> assertEquals(2, immatureVo.getTotalCount()),
            () -> assertEquals(0, immatureVo.getMaturedCount()),
            () -> assertEquals(2, immatureVo.getObservingCount()),
            () -> assertEquals(0, immatureVo.getPromiseKeptCount()),
            () -> assertEquals(new BigDecimal("0.0000"), immatureVo.getRecoveryRate()),
            () -> assertNull(immatureVo.getAvgPreRiskScore())
        );

        List<CollectionEffectSummaryVo> mature = service.queryEffectSummary("POSTLOAN_V2", "APP", "PRIME",
            base.plusDays(40));
        CollectionEffectSummaryVo matureVo = mature.getFirst();
        assertAll(
            () -> assertEquals(2, matureVo.getTotalCount()),
            () -> assertEquals(2, matureVo.getMaturedCount()),
            () -> assertEquals(0, matureVo.getObservingCount()),
            () -> assertEquals(1, matureVo.getPromiseKeptCount()),
            () -> assertEquals(1, matureVo.getPromiseBrokenCount()),
            () -> assertEquals(new BigDecimal("400.00"), matureVo.getRecoveredAmount()),
            () -> assertEquals(new BigDecimal("1500.00"), matureVo.getOverdueAmount()),
            () -> assertEquals(new BigDecimal("0.2667"), matureVo.getRecoveryRate()),
            () -> assertEquals(new BigDecimal("700.00"), matureVo.getAvgPreRiskScore()),
            () -> assertEquals(new BigDecimal("575.00"), matureVo.getAvgPostRiskScore()),
            () -> assertEquals(new BigDecimal("-125.00"), matureVo.getAvgRiskChange())
        );
    }

    private RiskCollectionOutcome outcomeOf(Long id, String result, String status, LocalDateTime end,
                                             String pre, String post, String recovered, String overdue) {
        RiskCollectionOutcome outcome = new RiskCollectionOutcome();
        outcome.setOutcomeId(id);
        outcome.setStrategyVersion("POSTLOAN_V2");
        outcome.setChannel("APP");
        outcome.setCustomerGroup("PRIME");
        outcome.setCollectionResult(result);
        outcome.setMaturityStatus(status);
        outcome.setObservationEndTime(end);
        outcome.setPreRiskScore(new BigDecimal(pre));
        outcome.setPostRiskScore(new BigDecimal(post));
        outcome.setRecoveredAmount(new BigDecimal(recovered));
        outcome.setOverdueAmount(new BigDecimal(overdue));
        return outcome;
    }

    private RiskEvent event(String id, String type, LocalDateTime occurred, Map<String, Object> snapshot) {
        RemoteRiskEventBo payload = new RemoteRiskEventBo();
        payload.setEventId(id);
        payload.setEventType(type);
        payload.setCustomerId(10L);
        payload.setLoanContractId(9L);
        payload.setOccurredAt(occurred);
        payload.setContextSnapshot(snapshot);
        payload.setExtensions(Map.of("channel", "APP", "customerGroup", "PRIME"));
        RiskEvent event = new RiskEvent();
        event.setEventId(id);
        event.setEventType(type);
        event.setCustomerId(10L);
        event.setLoanContractId(9L);
        event.setOccurredTime(occurred);
        event.setPayloadData(jsonMapper.writeValueAsString(payload));
        return event;
    }
}
