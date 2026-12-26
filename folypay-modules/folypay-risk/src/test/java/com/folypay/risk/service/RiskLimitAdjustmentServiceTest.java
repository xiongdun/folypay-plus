package com.folypay.risk.service;

import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditLine;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.vo.LimitAdjustmentRecommendationVo;
import com.folypay.risk.enums.ActionType;
import com.folypay.risk.event.RiskActionApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiskLimitAdjustmentServiceTest {

    @Mock
    private DecisionApplicationService decisionService;
    @Mock
    private RiskActionApplicationService actionService;
    @Mock
    private RemoteCreditService remoteCreditService;

    private RiskLimitAdjustmentService service;

    @BeforeEach
    void setUp() {
        service = new RiskLimitAdjustmentService(decisionService, actionService);
        ReflectionTestUtils.setField(service, "remoteCreditService", remoteCreditService);
    }

    @Test
    void shouldRecommendIncreaseForGoodRepaymentThroughLimitAdjustSceneWithEvidenceAndDecision() {
        RemoteCreditLine line = new RemoteCreditLine();
        line.setTotalAmount(new BigDecimal("1000.00"));
        line.setUsedAmount(new BigDecimal("200.00"));
        line.setBizStatus("NORMAL");
        when(remoteCreditService.getLineByContractId(100L)).thenReturn(line);
        RemoteRiskDecisionVo decision = new RemoteRiskDecisionVo();
        decision.setDecisionId(900L);
        decision.setRequestId("LMT-1");
        decision.setFinalFlag(true);
        decision.setProcessStatus("SUCCESS");
        decision.setRiskResult("PASS");
        when(decisionService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(decision);
        RiskAction action = action(55L, "RA55", "INCREASE_LIMIT");
        when(actionService.create(any(), any(), eq(ActionType.INCREASE_LIMIT), eq("COMMAND"), eq("NOT_REQUIRED"),
            eq(new BigDecimal("1200.00")), eq(900L))).thenReturn(action);

        RiskEvent event = event("E-REPAY", "REPAY_VERIFIED");
        RiskBehaviorView behavior = behavior("N", "1000.00", 3, 0);
        RiskAlert alert = alert();
        LimitAdjustmentRecommendationVo vo = service.advise(event, behavior, alert);

        ArgumentCaptor<RemoteRiskDecisionBo> requestCaptor = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(decisionService).evaluate(requestCaptor.capture());
        RemoteRiskDecisionBo request = requestCaptor.getValue();
        assertAll(
            () -> assertEquals("INCREASE", vo.getRecommendation()),
            () -> assertEquals(new BigDecimal("1200.00"), vo.getTargetAmount()),
            () -> assertEquals(900L, vo.getDecisionId()),
            () -> assertEquals("FINAL", vo.getDecisionStatus()),
            () -> assertEquals("PASS", vo.getDecisionResult()),
            () -> assertEquals("ACTION_CREATED", vo.getExecutionStatus()),
            () -> assertEquals("INCREASE_LIMIT", vo.getActionType()),
            () -> assertEquals(55L, vo.getActionId()),
            () -> assertEquals("RA55", vo.getActionRequestId()),
            () -> assertEquals("PENDING", vo.getApprovalStatus()),
            () -> assertTrue(vo.getEvidence().get("triggerEventId").equals("E-REPAY")),
            () -> assertTrue(vo.getEvidence().get("sourceEventIds").toString().contains("E0")),
            () -> assertEquals(900L, vo.getEvidence().get("decisionId")),
            () -> assertEquals(7L, vo.getEvidence().get("alertId")),
            () -> assertEquals("POSTLOAN_V2", vo.getEvidence().get("strategyVersion")),
            () -> assertEquals("LIMIT_ADJUST", request.getSceneCode()),
            () -> assertEquals("LIMIT_ADJUST", request.getBizType()),
            () -> assertEquals("POSTLOAN", request.getContextSnapshot().get("source")),
            () -> assertEquals("INCREASE", request.getContextSnapshot().get("recommendation")),
            () -> assertEquals(new BigDecimal("1000.00"), request.getContextSnapshot().get("currentAmount")),
            () -> assertEquals(new BigDecimal("1200.00"), request.getContextSnapshot().get("targetAmount")),
            () -> assertEquals("E-REPAY", request.getContextSnapshot().get("triggerEventId")),
            () -> assertEquals("limit-adjust-v1", request.getExtensions().get("contextVersion")),
            () -> verify(actionService).create(eq(alert), eq(event), eq(ActionType.INCREASE_LIMIT), eq("COMMAND"),
                eq("NOT_REQUIRED"), eq(new BigDecimal("1200.00")), eq(900L))
        );
        LimitAdjustmentRecommendationVo again = service.advise(event, behavior, alert);
        ArgumentCaptor<RemoteRiskDecisionBo> repeated = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(decisionService, times(2)).evaluate(repeated.capture());
        assertEquals(request.getRequestId(), repeated.getAllValues().get(1).getRequestId());
        assertTrue(again.getDecisionRequestId().startsWith("LMT-"));
    }

    @Test
    void shouldRecommendDecreaseAndFreezeWhenBehaviorDeteriorates() {
        RemoteRiskDecisionVo reduceDecision = decision(901L);
        when(decisionService.evaluate(any())).thenReturn(reduceDecision);
        RiskAction reduceAction = action(56L, "RA56", "REDUCE_LIMIT");
        when(actionService.create(any(), any(), eq(ActionType.REDUCE_LIMIT), any(), any(), any(), eq(901L)))
            .thenReturn(reduceAction);

        RiskEvent overdue = event("E-OVERDUE", "OVERDUE");
        RiskBehaviorView decline = behavior("Y", "800.00", 0, 0);
        LimitAdjustmentRecommendationVo decrease = service.advise(overdue, decline, alert(),
            new BigDecimal("1000.00"), new BigDecimal("100.00"), "NORMAL");

        assertAll(
            () -> assertEquals("DECREASE", decrease.getRecommendation()),
            () -> assertEquals(new BigDecimal("700.00"), decrease.getTargetAmount()),
            () -> assertEquals("REDUCE_LIMIT", decrease.getActionType()),
            () -> assertEquals(901L, decrease.getDecisionId()),
            () -> assertEquals("Y", decrease.getEvidence().get("currentOverdueFlag"))
        );

        RemoteRiskDecisionVo freezeDecision = decision(902L);
        when(decisionService.evaluate(any())).thenReturn(freezeDecision);
        RiskAction freezeAction = action(57L, "RA57", "FREEZE");
        when(actionService.create(any(), any(), eq(ActionType.FREEZE), any(), any(), eq(null), eq(902L)))
            .thenReturn(freezeAction);
        RiskBehaviorView severe = behavior("Y", "400.00", 0, 1);
        LimitAdjustmentRecommendationVo freeze = service.advise(overdue, severe, alert(),
            new BigDecimal("1000.00"), new BigDecimal("100.00"), "NORMAL");

        assertAll(
            () -> assertEquals("FREEZE", freeze.getRecommendation()),
            () -> assertNull(freeze.getTargetAmount()),
            () -> assertEquals("FREEZE", freeze.getActionType()),
            () -> assertEquals(902L, freeze.getDecisionId()),
            () -> assertEquals(1, freeze.getEvidence().get("lostContactCount")),
            () -> verify(actionService).create(any(), eq(overdue), eq(ActionType.FREEZE), eq("COMMAND"),
                eq("NOT_REQUIRED"), eq(null), eq(902L))
        );
    }

    @Test
    void shouldRecommendMaintainWithoutActionAndUnfreezeAfterRecovery() {
        RiskEvent event = event("E-MAINTAIN", "REPAY_VERIFIED");
        LimitAdjustmentRecommendationVo maintain = service.advise(event,
            behavior("N", "780.00", 0, 0), alert(), new BigDecimal("1000.00"), BigDecimal.ZERO, "NORMAL");
        assertAll(
            () -> assertEquals("MAINTAIN", maintain.getRecommendation()),
            () -> assertEquals("NOT_REQUIRED", maintain.getDecisionStatus()),
            () -> assertEquals("MAINTAIN", maintain.getExecutionStatus()),
            () -> verify(decisionService, never()).evaluate(any()),
            () -> verify(actionService, never()).create(any(), any(), any(), any(), any(), any(), any())
        );

        RemoteRiskDecisionVo decision = decision(903L);
        when(decisionService.evaluate(any())).thenReturn(decision);
        RiskAction unfreezeAction = action(58L, "RA58", "UNFREEZE");
        when(actionService.create(any(), any(), eq(ActionType.UNFREEZE), any(), any(), eq(null), eq(903L)))
            .thenReturn(unfreezeAction);
        LimitAdjustmentRecommendationVo unfreeze = service.advise(event,
            behavior("N", "900.00", 2, 0), alert(), new BigDecimal("1000.00"), BigDecimal.ZERO, "FROZEN");

        assertAll(
            () -> assertEquals("UNFREEZE", unfreeze.getRecommendation()),
            () -> assertEquals("FROZEN", unfreeze.getEvidence().get("lineStatus")),
            () -> assertEquals("UNFREEZE", unfreeze.getActionType()),
            () -> assertEquals(903L, unfreeze.getDecisionId()),
            () -> assertEquals("ACTION_CREATED", unfreeze.getExecutionStatus())
        );
    }

    private RemoteRiskDecisionVo decision(Long id) {
        RemoteRiskDecisionVo decision = new RemoteRiskDecisionVo();
        decision.setDecisionId(id);
        decision.setFinalFlag(true);
        decision.setProcessStatus("SUCCESS");
        decision.setRiskResult("PASS");
        return decision;
    }

    private RiskAction action(Long id, String requestId, String type) {
        RiskAction action = new RiskAction();
        action.setActionId(id);
        action.setActionRequestId(requestId);
        action.setActionType(type);
        action.setApprovalStatus("PENDING");
        action.setActionStatus("PENDING");
        return action;
    }

    private RiskAlert alert() {
        RiskAlert alert = new RiskAlert();
        alert.setAlertId(7L);
        alert.setAlertNo("AL7");
        alert.setCustomerId(11L);
        alert.setCreditContractId(100L);
        alert.setAlertLevel("LOW");
        alert.setStrategyVersion("POSTLOAN_V2");
        alert.setBehaviorScore(new BigDecimal("1000.00"));
        return alert;
    }

    private RiskEvent event(String id, String type) {
        RiskEvent event = new RiskEvent();
        event.setEventId(id);
        event.setEventType(type);
        event.setCustomerId(11L);
        event.setProductId(5L);
        event.setCreditContractId(100L);
        event.setLoanContractId(22L);
        event.setOccurredTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        event.setReceivedTime(LocalDateTime.of(2026, 12, 15, 12, 1));
        return event;
    }

    private RiskBehaviorView behavior(String overdue, String score, int repaymentCount, int lostContactCount) {
        RiskBehaviorView behavior = new RiskBehaviorView();
        behavior.setCurrentOverdueFlag(overdue);
        behavior.setBehaviorScore(new BigDecimal(score));
        behavior.setRepaymentCount(repaymentCount);
        behavior.setLostContactCount(lostContactCount);
        behavior.setOverdueCount("Y".equals(overdue) ? 1 : 0);
        behavior.setAsOfTime(LocalDateTime.of(2026, 12, 15, 12, 0));
        behavior.setSourceEventIds("E0,E1");
        return behavior;
    }
}
