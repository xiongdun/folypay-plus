package com.folypay.risk.event;

import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskCollectionOutcome;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskPostloanSample;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
import com.folypay.risk.mapper.RiskPostloanSampleMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

/** 承诺还款和失联结果的预警、样本、策略及客群关联测试。 */
@ExtendWith(MockitoExtension.class)
class RiskCollectionEffectServiceTest {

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

    @ParameterizedTest
    @ValueSource(strings = {"PROMISE_PAY", "LOST_CONTACT"})
    void shouldLinkOutcomeToAlertSampleStrategyAndSegment(String result) {
        RiskAlert alert = new RiskAlert();
        alert.setAlertId(7L);
        alert.setAlertNo("AL7");
        alert.setStrategyVersion("POSTLOAN_V1");
        RiskAction action = new RiskAction();
        action.setActionId(8L);
        when(alertMapper.selectById(7L)).thenReturn(alert);
        when(actionMapper.selectOne(any())).thenReturn(action);
        when(outcomeMapper.selectOne(any())).thenReturn(null);
        RiskEvent event = event(result);

        List<RiskCollectionOutcome> outcomes = service.record(event);

        assertEquals(1, outcomes.size());
        RiskCollectionOutcome outcome = outcomes.getFirst();
        assertAll(
            () -> assertEquals(7L, outcome.getAlertId()),
            () -> assertEquals(8L, outcome.getActionId()),
            () -> assertNotNull(outcome.getSampleId()),
            () -> assertEquals("POSTLOAN_V1", outcome.getStrategyVersion()),
            () -> assertEquals("APP", outcome.getChannel()),
            () -> assertEquals("PRIME", outcome.getCustomerGroup()),
            () -> assertEquals(result, outcome.getCollectionResult())
        );
        verify(sampleMapper).insert(any(RiskPostloanSample.class));
        verify(outcomeMapper).insert(any(RiskCollectionOutcome.class));
        verify(actionMapper).updateById(argThat((RiskAction updated) ->
            "OBSERVING".equals(updated.getEffectStatus()) && updated.getEffectResult().contains(result)));

        when(outcomeMapper.selectList(any())).thenReturn(outcomes);
        assertEquals(1, service.queryPerformance("POSTLOAN_V1", "APP", "PRIME").size());
    }

    private RiskEvent event(String result) {
        RemoteRiskEventBo payload = new RemoteRiskEventBo();
        payload.setEventId("E-" + result);
        payload.setEventType("COLLECTION_RESULT");
        payload.setContextSnapshot(Map.of("collectionResult", result, "riskAlertId", 7L,
            "promiseDate", "2026-12-20T00:00:00"));
        payload.setExtensions(Map.of("channel", "APP", "customerGroup", "PRIME"));
        RiskEvent event = new RiskEvent();
        event.setEventId(payload.getEventId());
        event.setEventType("COLLECTION_RESULT");
        event.setCustomerId(11L);
        event.setLoanContractId(22L);
        event.setOccurredTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        event.setPayloadData(jsonMapper.writeValueAsString(payload));
        return event;
    }
}
