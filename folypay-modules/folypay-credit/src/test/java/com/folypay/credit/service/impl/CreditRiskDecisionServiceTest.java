package com.folypay.credit.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 风险拒绝、技术异常、Outbox补偿与getDecision恢复对账测试。
 */
@ExtendWith(MockitoExtension.class)
class CreditRiskDecisionServiceTest {

    @Mock
    private ICreditOutboxEventService outboxService;
    @Mock
    private RiskService riskService;
    @Mock
    private ICreditApplyService creditApplyService;
    @Mock
    private ILoanApplyService loanApplyService;
    @Mock
    private CreditApplyMapper creditApplyMapper;
    @Mock
    private LoanApplyMapper loanApplyMapper;

    private final JsonMapper jsonMapper = new JsonMapper();
    private CreditRiskDecisionService decisionService;

    @BeforeEach
    void setup() {
        decisionService = new CreditRiskDecisionService(outboxService, riskService, creditApplyService,
            loanApplyService, creditApplyMapper, loanApplyMapper, jsonMapper);
    }

    @AfterEach
    void teardown() {
        decisionService.shutdown();
    }

    private CreditOutboxEvent buildEvent(String status) {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        apply.setCustomerId(2L);
        apply.setProductId(3L);
        RemoteRiskDecisionBo request = RiskDecisionRequestFactory.creditRequest(apply);
        String payload = jsonMapper.writeValueAsString(request);
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(10L);
        event.setSceneCode("CREDIT");
        event.setRequestId("CA1");
        event.setAggregateId("1");
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        event.setPublishStatus(status);
        return event;
    }

    private RiskResult result(String route) {
        RiskResult result = new RiskResult();
        result.setDecisionId(99L);
        result.setRequestId("CA1");
        result.setProcessStatus("SUCCESS");
        result.setRiskResult(route);
        result.setFinalFlag(true);
        return result;
    }

    private RiskResult fraudPass() {
        RiskResult result = result("PASS");
        result.setDecisionId(77L);
        result.setFraudScore(new java.math.BigDecimal("12"));
        return result;
    }

    private String scene(RemoteRiskDecisionBo request) {
        return request == null ? null : request.getSceneCode();
    }

    @Test
    void testCreditRejectRunsOnlyAfterFraudPassIsWrittenBack() {
        CreditOutboxEvent event = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult fraud = fraudPass();
        RiskResult reject = result("REJECT");
        when(riskService.evaluate(any())).thenAnswer(invocation ->
            "FRAUD".equals(scene(invocation.getArgument(0))) ? fraud : reject);

        assertDoesNotThrow(() -> decisionService.process(10L));

        verify(creditApplyService).applyRiskResult(1L, reject);
        verify(outboxService).markCompleted(10L);
        ArgumentCaptor<RemoteRiskDecisionBo> requests = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService, times(2)).evaluate(requests.capture());
        assertEquals(List.of("FRAUD", "CREDIT"), requests.getAllValues().stream().map(this::scene).toList());
        assertEquals(77L, reject.getExtensions().get("fraudDecisionId"));
        assertEquals("PASSED", reject.getExtensions().get("fraudGate"));
    }

    @Test
    void testRiskTimeoutBecomesRetryableFailureAndDoesNotPropagate() {
        CreditOutboxEvent event = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(event);
        when(riskService.evaluate(any())).thenThrow(new ServiceException("timeout"));

        assertDoesNotThrow(() -> decisionService.process(10L));

        ArgumentCaptor<RiskResult> captor = ArgumentCaptor.forClass(RiskResult.class);
        verify(creditApplyService).applyRiskResult(eq(1L), captor.capture());
        assertEquals("FAIL", captor.getValue().getProcessStatus());
        assertEquals("FAIL", captor.getValue().getRiskResult());
        assertFalse(captor.getValue().getFinalFlag());
        verify(outboxService).markRetry(eq(10L), contains("timeout"));
        ArgumentCaptor<RemoteRiskDecisionBo> request = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService).evaluate(request.capture());
        assertEquals("FRAUD", request.getValue().getSceneCode());
    }

    @Test
    void testInterruptedCallbackRecoversByGetDecisionWithoutEvaluate() {
        CreditOutboxEvent event = buildEvent("PROCESSING");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult fraud = fraudPass();
        RiskResult pass = result("PASS");
        when(riskService.getDecision("FRAUD", "CA1")).thenReturn(fraud);
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(pass);

        decisionService.process(10L);

        verify(riskService).getDecision("FRAUD", "CA1");
        verify(riskService).getDecision("CREDIT", "CA1");
        verify(riskService, never()).evaluate(any());
        verify(outboxService).saveDecision(10L, pass);
        verify(creditApplyService).applyRiskResult(1L, pass);
        assertEquals(77L, pass.getExtensions().get("fraudDecisionId"));
    }

    @Test
    void testStoredResultIsUsedWhenCreditWritebackPreviouslyFailed() {
        CreditOutboxEvent event = buildEvent("DECIDED");
        RiskResult pass = result("PASS");
        event.setDecisionId(99L);
        event.setResultPayload(jsonMapper.writeValueAsString(pass));
        when(outboxService.queryById(10L)).thenReturn(event);

        decisionService.process(10L);

        verify(riskService, never()).evaluate(any());
        verify(riskService, never()).getDecision(any(), any());
        verify(creditApplyService).applyRiskResult(1L, pass);
    }

    @Test
    void testScheduledReconcileUsesOriginalBusinessKeys() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        when(creditApplyMapper.selectList(any())).thenReturn(List.of(apply));
        when(loanApplyMapper.selectList(any())).thenReturn(List.of());
        RiskResult reject = result("REJECT");
        when(riskService.getDecision("FRAUD", "CA1")).thenReturn(fraudPass());
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(reject);

        int recovered = decisionService.reconcile(100);

        assertEquals(1, recovered);
        verify(creditApplyService).applyRiskResult(1L, reject);
        verify(riskService).getDecision("FRAUD", "CA1");
        verify(riskService).getDecision("CREDIT", "CA1");
        verify(riskService, never()).evaluate(any());
        verify(loanApplyService, never()).applyRiskResult(any(), any());
    }

    @Test
    void testReconcileUsesVersionedRiskRequestId() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        when(creditApplyMapper.selectList(any())).thenReturn(List.of(apply));
        when(loanApplyMapper.selectList(any())).thenReturn(List.of());
        com.folypay.credit.mapper.CreditApplyVersionMapper versionMapper =
            mock(com.folypay.credit.mapper.CreditApplyVersionMapper.class);
        com.folypay.credit.domain.CreditApplyVersion version = new com.folypay.credit.domain.CreditApplyVersion();
        version.setApplyId(1L);
        version.setVersionNo(2);
        version.setRiskRequestId("CA1-V2");
        when(versionMapper.selectLatestByApplyId(1L)).thenReturn(version);
        org.springframework.test.util.ReflectionTestUtils.setField(decisionService,
            "creditApplyVersionMapper", versionMapper);
        RiskResult pass = result("PASS");
        pass.setRequestId("CA1-V2");
        RiskResult fraud = fraudPass();
        fraud.setRequestId("CA1-V2");
        when(riskService.getDecision("FRAUD", "CA1-V2")).thenReturn(fraud);
        when(riskService.getDecision("CREDIT", "CA1-V2")).thenReturn(pass);

        int recovered = decisionService.reconcile(100);

        assertEquals(1, recovered);
        verify(riskService).getDecision("CREDIT", "CA1-V2");
        verify(riskService, never()).getDecision("CREDIT", "CA1");
        verify(creditApplyService).applyRiskResult(1L, pass);
    }

    @Test
    void testReconcileCoversLimitAdjustAndProcessingSupplements() {
        when(creditApplyMapper.selectList(any())).thenReturn(List.of());
        when(loanApplyMapper.selectList(any())).thenReturn(List.of());
        com.folypay.credit.mapper.CreditRiskActionMapper actionMapper =
            mock(com.folypay.credit.mapper.CreditRiskActionMapper.class);
        com.folypay.credit.service.CreditLimitAdjustService adjustService =
            mock(com.folypay.credit.service.CreditLimitAdjustService.class);
        com.folypay.credit.mapper.CreditInstallmentSupplementMapper supplementMapper =
            mock(com.folypay.credit.mapper.CreditInstallmentSupplementMapper.class);
        InstallmentJourneyServiceImpl journeyService = mock(InstallmentJourneyServiceImpl.class);
        com.folypay.credit.domain.CreditRiskAction action = new com.folypay.credit.domain.CreditRiskAction();
        action.setCreditActionId(5L);
        action.setActionRequestId("LIM-1");
        action.setActionType("LIMIT_ADJUST");
        action.setActionStatus("PROCESSING");
        when(actionMapper.selectList(any())).thenReturn(List.of(action));
        RiskResult limitResult = result("PASS");
        limitResult.setRequestId("LIM-1");
        when(riskService.getDecision("LIMIT_ADJUST", "LIM-1")).thenReturn(limitResult);
        com.folypay.credit.domain.CreditInstallmentSupplement supplement =
            new com.folypay.credit.domain.CreditInstallmentSupplement();
        supplement.setSupplementId(6L);
        supplement.setApplyId(1L);
        supplement.setCustomerId(2L);
        supplement.setRequestId("SUP-1");
        supplement.setStatus("PROCESSING");
        when(supplementMapper.selectList(any())).thenReturn(List.of(supplement));
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        apply.setMallOrderNo("MO1");
        when(creditApplyMapper.selectById(1L)).thenReturn(apply);
        com.folypay.credit.api.domain.RemoteCreditActionVo receipt =
            new com.folypay.credit.api.domain.RemoteCreditActionVo();
        receipt.setStatus("SUCCESS");
        when(journeyService.getSupplement("MO1", "CA1", 2L, "SUP-1")).thenReturn(receipt);
        org.springframework.test.util.ReflectionTestUtils.setField(decisionService,
            "creditRiskActionMapper", actionMapper);
        org.springframework.test.util.ReflectionTestUtils.setField(decisionService,
            "creditLimitAdjustService", adjustService);
        org.springframework.test.util.ReflectionTestUtils.setField(decisionService,
            "creditInstallmentSupplementMapper", supplementMapper);
        org.springframework.test.util.ReflectionTestUtils.setField(decisionService,
            "installmentJourneyService", journeyService);

        int recovered = decisionService.reconcile(100);

        assertEquals(2, recovered);
        verify(adjustService).applyRiskResult("LIM-1", limitResult);
        verify(journeyService).getSupplement("MO1", "CA1", 2L, "SUP-1");
    }

    @Test
    void testCompensationReusesSameOutboxRequest() {
        CreditOutboxEvent event = buildEvent("RETRY");
        when(outboxService.listPending(50)).thenReturn(List.of(event));
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult fraud = fraudPass();
        RiskResult reject = result("REJECT");
        when(riskService.getDecision("FRAUD", "CA1")).thenReturn(null);
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(null);
        when(riskService.evaluate(any())).thenAnswer(invocation ->
            "FRAUD".equals(scene(invocation.getArgument(0))) ? fraud : reject);

        int count = decisionService.compensate(50);

        assertEquals(1, count);
        verify(riskService).getDecision("CREDIT", "CA1");
        ArgumentCaptor<RemoteRiskDecisionBo> requests = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService, times(2)).evaluate(requests.capture());
        assertEquals(List.of("FRAUD", "CREDIT"), requests.getAllValues().stream().map(this::scene).toList());
        verify(creditApplyService).applyRiskResult(eq(1L), any(RiskResult.class));
    }

    @Test
    void testPendingAcceptResponseIsMarkedSubmittedAndNotTreatedAsFailure() {
        CreditOutboxEvent event = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult pending = new RiskResult();
        pending.setDecisionId(88L);
        pending.setRequestId("CA1");
        pending.setProcessStatus("PENDING");
        pending.setFinalFlag(false);
        when(riskService.evaluate(any())).thenReturn(pending);

        decisionService.process(10L);

        verify(outboxService).markSubmitted(10L, 88L);
        verify(creditApplyService).applyRiskResult(1L, pending);
        verify(outboxService, never()).saveDecision(any(), any());
        verify(outboxService, never()).markCompleted(any());
        verify(outboxService, never()).markRetry(any(), any());
    }

    @Test
    void testTechnicalFailureResponseIsNotCachedAsFinalRecoveryPayload() {
        CreditOutboxEvent event = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult failure = RiskResult.technicalFailure("CA1", "retryable");
        when(riskService.evaluate(any())).thenReturn(failure);

        decisionService.process(10L);

        verify(outboxService, never()).saveDecision(any(), any());
        verify(outboxService).markRetry(10L, "retryable");
        verify(creditApplyService).applyRiskResult(1L, failure);
    }

    @Test
    void testFraudRejectStopsBeforeCreditDecision() {
        CreditOutboxEvent event = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult fraud = result("REJECT");
        fraud.setDecisionId(77L);
        when(riskService.evaluate(any())).thenReturn(fraud);

        decisionService.process(10L);

        verify(riskService).getDecision("FRAUD", "CA1");
        verify(riskService, never()).getDecision("CREDIT", "CA1");
        verify(riskService, never()).evaluate(argThat(request -> "CREDIT".equals(request.getSceneCode())));
        assertEquals(Boolean.TRUE, fraud.getExtensions().get("creditDecisionSkipped"));
        assertEquals("FRAUD", fraud.getExtensions().get("blockedByScene"));
        verify(creditApplyService).applyRiskResult(1L, fraud);
    }

    @Test
    void testFraudManualStopsBeforeCreditDecision() {
        CreditOutboxEvent event = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult fraud = result("MANUAL");
        fraud.setDecisionId(78L);
        fraud.setFinalFlag(false);
        when(riskService.evaluate(any())).thenReturn(fraud);

        decisionService.process(10L);

        verify(riskService).getDecision("FRAUD", "CA1");
        verify(riskService, never()).getDecision("CREDIT", "CA1");
        verify(riskService, never()).evaluate(argThat(request -> "CREDIT".equals(request.getSceneCode())));
        assertEquals("FRAUD_NOT_PASSED", fraud.getExtensions().get("creditSkipReason"));
        verify(creditApplyService).applyRiskResult(1L, fraud);
    }

    @Test
    void testFraudFailureIsRetriedWithoutRunningCredit() {
        CreditOutboxEvent event = buildEvent("RETRY");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult failed = RiskResult.technicalFailure("CA1", "previous failure");
        RiskResult retried = fraudPass();
        RiskResult credit = result("PASS");
        when(riskService.getDecision("FRAUD", "CA1")).thenReturn(failed);
        when(riskService.evaluate(any())).thenAnswer(invocation -> {
            RemoteRiskDecisionBo request = invocation.getArgument(0);
            if ("FRAUD".equals(request.getSceneCode())) {
                return retried;
            }
            return credit;
        });

        decisionService.process(10L);

        ArgumentCaptor<RemoteRiskDecisionBo> requests = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService, times(2)).evaluate(requests.capture());
        assertEquals(List.of("FRAUD", "CREDIT"), requests.getAllValues().stream().map(this::scene).toList());
        verify(creditApplyService).applyRiskResult(1L, credit);
    }

    @Test
    void testReconcileResumesCreditAfterFraudReviewBecomesPass() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        when(creditApplyMapper.selectList(any())).thenReturn(List.of(apply));
        when(loanApplyMapper.selectList(any())).thenReturn(List.of());
        when(riskService.getDecision("FRAUD", "CA1")).thenReturn(fraudPass());
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(null);
        when(outboxService.queryDecisionRequest("CREDIT", "CA1")).thenReturn(buildEvent("SUCCESS"));
        RiskResult credit = result("PASS");
        when(riskService.evaluate(any())).thenReturn(credit);

        int recovered = decisionService.reconcile(100);

        assertEquals(1, recovered);
        ArgumentCaptor<RemoteRiskDecisionBo> request = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService).evaluate(request.capture());
        assertEquals("CREDIT", request.getValue().getSceneCode());
        verify(creditApplyService).applyRiskResult(1L, credit);
        assertEquals(77L, credit.getExtensions().get("fraudDecisionId"));
    }

    @Test
    void testImmediateTriggerRunsOnlyAfterCommit() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
        try {
            decisionService.triggerAfterCommit(10L);
            verify(outboxService, never()).queryById(any());

            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCommit();
            }
            verify(outboxService, timeout(2000)).queryById(10L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void testImmediateTriggerDoesNotBlockCommitCallback() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(outboxService.queryById(10L)).thenAnswer(invocation -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return null;
        });
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
        ExecutorService caller = Executors.newSingleThreadExecutor();
        try {
            decisionService.triggerAfterCommit(10L);
            TransactionSynchronization synchronization =
                TransactionSynchronizationManager.getSynchronizations().getFirst();

            caller.submit(synchronization::afterCommit).get(1, TimeUnit.SECONDS);
            assertTrue(entered.await(1, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            caller.shutdownNow();
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }
}
