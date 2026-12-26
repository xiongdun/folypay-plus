package com.folypay.risk.event;

import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.enums.ActionType;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskAlertMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 风险处置超时、重试、拒绝与对账状态冲突测试。 */
@ExtendWith(MockitoExtension.class)
class RiskActionApplicationServiceTest {

    @Mock
    private RiskActionMapper actionMapper;
    @Mock
    private RemoteCreditService remoteCreditService;
    @Mock
    private RiskAlertMapper alertMapper;
    @Spy
    private JsonMapper jsonMapper = new JsonMapper();

    @InjectMocks
    private RiskActionApplicationService service;

    @BeforeEach
    void setup() {
        ReflectionTestUtils.setField(service, "remoteCreditService", remoteCreditService);
        lenient().when(actionMapper.updateById(any(RiskAction.class))).thenReturn(1);
        lenient().when(actionMapper.update(any(), any())).thenReturn(1);
    }

    @Test
    void shouldQuerySameRequestAfterTimeoutWithoutExecutingAgain() {
        RiskAction action = action("EXECUTING");
        action.setTimeoutTime(LocalDateTime.now().minusSeconds(1));
        when(actionMapper.selectById(1L)).thenReturn(action);
        when(actionMapper.selectOne(any())).thenReturn(action);
        when(remoteCreditService.getRiskAction("RA1")).thenReturn(receipt("SUCCESS"));

        RiskAction result = service.dispatch(1L);

        assertEquals("SUCCESS", result.getActionStatus());
        assertEquals("MATCHED", result.getReconcileStatus());
        verify(remoteCreditService).getRiskAction("RA1");
        verify(remoteCreditService, never()).executeRiskAction(any());
    }

    @Test
    void shouldRetryTechnicalFailureWithSameRequestId() {
        RiskAction action = action("PENDING");
        when(actionMapper.selectById(1L)).thenReturn(action);
        when(remoteCreditService.executeRiskAction(any())).thenThrow(new RuntimeException("timeout"));
        when(remoteCreditService.getRiskAction("RA1")).thenReturn(null);

        RiskAction result = service.dispatch(1L);

        assertEquals("FAILED", result.getActionStatus());
        assertEquals("RA1", result.getActionRequestId());
        assertNotNull(result.getNextRetryTime());
        verify(remoteCreditService).executeRiskAction(any());
        verify(remoteCreditService).getRiskAction("RA1");
    }

    @Test
    void shouldMoveCreditRejectionToManualInsteadOfSuccess() {
        RiskAction action = action("PENDING");
        when(actionMapper.selectById(1L)).thenReturn(action);
        when(remoteCreditService.executeRiskAction(any())).thenReturn(receipt("REJECTED"));

        RiskAction result = service.dispatch(1L);

        assertEquals("MANUAL", result.getActionStatus());
        assertNotEquals("SUCCESS", result.getActionStatus());
        assertEquals("credit拒绝", result.getCreditRejectReason());
    }

    @Test
    void shouldFlagTerminalConflictWithoutOverwritingSuccess() {
        RiskAction action = action("SUCCESS");
        when(actionMapper.selectOne(any())).thenReturn(action);
        when(remoteCreditService.getRiskAction("RA1")).thenReturn(receipt("REJECTED"));

        RiskAction result = service.reconcile("RA1");

        assertEquals("SUCCESS", result.getActionStatus());
        assertEquals("MISMATCHED", result.getReconcileStatus());
    }

    @Test
    void shouldAutoDispatchApprovedFreezeAfterTransactionCommit() {
        configurePostloan(true, true, true, Duration.ofHours(24));
        RiskAlert alert = alert(7L);
        RiskEvent event = event("E-AUTO");
        AtomicReference<RiskAction> created = new AtomicReference<>();
        when(actionMapper.selectOne(any())).thenReturn(null);
        when(actionMapper.insert(any(RiskAction.class))).thenAnswer(invocation -> {
            created.set(invocation.getArgument(0));
            return 1;
        });
        when(actionMapper.selectById(any())).thenAnswer(invocation -> created.get());
        when(remoteCreditService.executeRiskAction(any())).thenAnswer(invocation -> {
            RemoteCreditActionVo response = receipt("SUCCESS");
            response.setActionRequestId(((RemoteCreditActionBo) invocation.getArgument(0)).getActionRequestId());
            return response;
        });
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            RiskAction action = service.create(alert, event, ActionType.FREEZE, "COMMAND", "APPROVED", null);

            assertEquals("APPROVED", action.getApprovalStatus());
            verify(remoteCreditService, never()).executeRiskAction(any());
            var synchronizations = org.springframework.transaction.support.TransactionSynchronizationManager
                .getSynchronizations();
            assertFalse(synchronizations.isEmpty());
            synchronizations.forEach(org.springframework.transaction.support.TransactionSynchronization::afterCommit);
            verify(remoteCreditService).executeRiskAction(any());
            assertEquals("SUCCESS", action.getActionStatus());
            assertEquals(action.getActionRequestId(), created.get().getActionRequestId());
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldPersistLimitAdjustDecisionAssociationAndEvidenceInCommand() {
        configurePostloan(true, false, true, Duration.ofHours(24));
        RiskAlert alert = alert(9L);
        alert.setBehaviorScore(new java.math.BigDecimal("1000.00"));
        alert.setEvidenceData("{\"triggerEventId\":\"E-DEC\"}");
        RiskEvent event = event("E-DEC");
        AtomicReference<RiskAction> created = new AtomicReference<>();
        when(actionMapper.selectOne(any())).thenReturn(null);
        when(actionMapper.insert(any(RiskAction.class))).thenAnswer(invocation -> {
            created.set(invocation.getArgument(0));
            return 1;
        });

        RiskAction action = service.create(alert, event, ActionType.INCREASE_LIMIT, "COMMAND", "NOT_REQUIRED",
            new java.math.BigDecimal("1200.00"), 900L);

        assertAll(
            () -> assertEquals(900L, action.getDecisionId()),
            () -> assertEquals("PENDING", action.getApprovalStatus()),
            () -> assertEquals("PENDING", action.getActionStatus()),
            () -> assertTrue(action.getRequestPayload().contains("\"decisionId\":900")),
            () -> assertTrue(action.getRequestPayload().contains("\"triggerEventId\":\"E-DEC\"")),
            () -> assertTrue(action.getRequestPayload().contains("\"recommendation\"")
                || action.getRequestPayload().contains("\"actionType\":\"INCREASE_LIMIT\"")),
            () -> assertEquals(action, created.get())
        );
    }

    @Test
    void shouldWaitForApprovalBeforeExecutingHighImpactAction() {
        configurePostloan(true, true, true, Duration.ofHours(24));
        RiskAlert alert = alert(8L);
        RiskEvent event = event("E-HIGH");
        AtomicReference<RiskAction> created = new AtomicReference<>();
        when(actionMapper.selectOne(any())).thenReturn(null);
        when(actionMapper.insert(any(RiskAction.class))).thenAnswer(invocation -> {
            created.set(invocation.getArgument(0));
            return 1;
        });
        when(actionMapper.selectById(any())).thenAnswer(invocation -> created.get());
        when(remoteCreditService.executeRiskAction(any())).thenAnswer(invocation -> {
            RemoteCreditActionVo response = receipt("SUCCESS");
            response.setActionRequestId(((RemoteCreditActionBo) invocation.getArgument(0)).getActionRequestId());
            return response;
        });

        RiskAction action = service.create(alert, event, ActionType.REDUCE_LIMIT, "COMMAND", "NOT_REQUIRED", null);
        RiskAction pending = service.dispatch(action.getActionId());

        assertEquals("PENDING", action.getApprovalStatus());
        assertEquals("PENDING", pending.getActionStatus());
        verify(remoteCreditService, never()).executeRiskAction(any());

        service.approve(action.getActionId(), 99L);

        verify(remoteCreditService).executeRiskAction(any());
        assertEquals("APPROVED", action.getApprovalStatus());
        assertEquals("SUCCESS", action.getActionStatus());
    }

    @Test
    void shouldRaiseBacklogAlertForLongPendingActionAndKeepOriginalRequest() {
        configurePostloan(true, true, true, Duration.ofHours(24));
        RiskAction action = action("EXECUTING");
        action.setCreateTime(LocalDateTime.now().minusHours(48));
        action.setCustomerId(11L);
        when(actionMapper.selectList(any())).thenReturn(List.of(action));
        when(alertMapper.selectOne(any())).thenReturn(null);
        when(alertMapper.insert(any(RiskAlert.class))).thenReturn(1);

        int alerted = service.alertStalePending(LocalDateTime.now(), 10);

        org.mockito.ArgumentCaptor<RiskAlert> captor = org.mockito.ArgumentCaptor.forClass(RiskAlert.class);
        verify(alertMapper).insert(captor.capture());
        RiskAlert alert = captor.getValue();
        assertEquals(1, alerted);
        assertAll(
            () -> assertEquals("DISPOSAL_BACKLOG", alert.getAlertType()),
            () -> assertEquals("RA1", alert.getSourceEventId()),
            () -> assertEquals("OPEN", alert.getAlertStatus()),
            () -> assertEquals("HIGH", alert.getAlertLevel()),
            () -> assertEquals("RA1", action.getActionRequestId()),
            () -> assertTrue(alert.getEvidenceData().contains("actionRequestId")),
            () -> assertTrue(alert.getEvidenceData().contains("approvalStatus"))
        );

        RiskAlert existing = alert;
        when(alertMapper.selectOne(any())).thenReturn(existing);
        service.alertStalePending(LocalDateTime.now(), 10);
        verify(alertMapper).updateById(existing);
        assertEquals("RA1", action.getActionRequestId());
    }

    @Test
    void shouldKeepDuplicateDispatchIdempotentForTerminalAction() {
        RiskAction action = action("SUCCESS");
        when(actionMapper.selectById(1L)).thenReturn(action);

        RiskAction result = service.dispatch(1L);

        assertSame(action, result);
        verify(remoteCreditService, never()).executeRiskAction(any());
    }

    private void configurePostloan(boolean enabled, boolean autoDispatch, boolean approvalRequired,
                                   Duration pendingAfter) {
        RiskPostloanProperties properties = new RiskPostloanProperties();
        properties.setEnabled(enabled);
        properties.setConfigurableStrategyEnabled(enabled);
        properties.setAutoDispatchEnabled(autoDispatch);
        properties.setHighImpactApprovalRequired(approvalRequired);
        properties.setPendingAlertAfter(pendingAfter);
        ReflectionTestUtils.setField(service, "postloanProperties", properties);
        ReflectionTestUtils.setField(service, "alertMapper", alertMapper);
    }

    private RiskAlert alert(Long id) {
        RiskAlert alert = new RiskAlert();
        alert.setAlertId(id);
        alert.setAlertNo("AL" + id);
        alert.setCustomerId(11L);
        alert.setLoanContractId(22L);
        alert.setLastChangeReason("test");
        return alert;
    }

    private RiskEvent event(String id) {
        RiskEvent event = new RiskEvent();
        event.setEventId(id);
        event.setCustomerId(11L);
        event.setLoanContractId(22L);
        return event;
    }

    private RiskAction action(String status) {
        RiskAction action = new RiskAction();
        action.setActionId(1L);
        action.setActionRequestId("RA1");
        action.setActionType("FREEZE");
        action.setActionStatus(status);
        action.setApprovalStatus("NOT_REQUIRED");
        action.setRequestPayload("{}");
        action.setAttemptNo(0);
        action.setRetryCount(0);
        action.setMaxRetryCount(5);
        return action;
    }

    private RemoteCreditActionVo receipt(String status) {
        RemoteCreditActionVo receipt = new RemoteCreditActionVo();
        receipt.setActionRequestId("RA1");
        receipt.setReceiptNo("CR1");
        receipt.setStatus(status);
        receipt.setReason("REJECTED".equals(status) ? "credit拒绝" : null);
        return receipt;
    }
}
