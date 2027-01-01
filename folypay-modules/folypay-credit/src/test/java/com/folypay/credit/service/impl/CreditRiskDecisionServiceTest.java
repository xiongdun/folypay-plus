package com.folypay.credit.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditInstallmentSupplement;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditInstallmentSupplementMapper;
import com.folypay.credit.mapper.CreditRiskActionMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.service.CreditLimitAdjustService;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("credit单场景风险决策投递、恢复与对账")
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

    private RiskResult result(String route, String processStatus) {
        RiskResult result = new RiskResult();
        result.setDecisionId(99L);
        result.setRequestId("CA1");
        result.setProcessStatus(processStatus);
        result.setRiskResult(route);
        result.setFinalFlag(true);
        return result;
    }

    private RiskResult result(String route) {
        return result(route, "SUCCESS");
    }

    @Test
    @DisplayName("CREDIT受理后只走通用评估路径并回写最终通过，不产生FRAUD请求")
    void testCreditAcceptedPassesThroughSingleGenericEvaluatePath() {
        CreditOutboxEvent event = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult pass = result("PASS");
        when(riskService.evaluate(any())).thenReturn(pass);

        decisionService.process(10L);

        ArgumentCaptor<RemoteRiskDecisionBo> requests = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService).evaluate(requests.capture());
        verify(riskService, never()).getDecision(any(), any());
        verify(outboxService).markProcessing(10L);
        verify(outboxService).saveDecision(10L, pass);
        verify(outboxService).markCompleted(10L);
        verify(creditApplyService).applyRiskResult(1L, pass);
        assertEquals("CREDIT", requests.getValue().getSceneCode());
        assertTrue(pass.getExtensions() == null || pass.getExtensions().isEmpty());
    }

    @Test
    @DisplayName("最终拒绝按单一CREDIT结论直接回写且不查询FRAUD")
    void testCreditFinalRejectWritesBackDirectlyWithoutFraudCall() {
        CreditOutboxEvent event = buildEvent("RETRY");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult reject = result("REJECT");
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(null);
        when(riskService.evaluate(any())).thenReturn(reject);

        decisionService.process(10L);

        verify(riskService).getDecision("CREDIT", "CA1");
        verify(riskService, never()).getDecision("FRAUD", "CA1");
        verify(riskService, never()).evaluate(argThat(request -> !"CREDIT".equals(request.getSceneCode())));
        verify(creditApplyService).applyRiskResult(1L, reject);
        verify(outboxService).markCompleted(10L);
    }

    @Test
    @DisplayName("处理中Outbox通过getDecision恢复不重复评估，FRAUD调用为零")
    void testProcessingOutboxRecoversByGetDecisionWithoutEvaluateOrFraud() {
        CreditOutboxEvent event = buildEvent("PROCESSING");
        when(outboxService.queryById(10L)).thenReturn(event);
        RiskResult pass = result("PASS");
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(pass);

        decisionService.process(10L);

        verify(riskService).getDecision("CREDIT", "CA1");
        verify(riskService, never()).evaluate(any());
        verify(riskService, never()).getDecision("FRAUD", "CA1");
        verify(outboxService).saveDecision(10L, pass);
        verify(creditApplyService).applyRiskResult(1L, pass);
        verify(outboxService).markCompleted(10L);
    }

    @Test
    @DisplayName("WAITING_DATA挂起登记已提交决策并在同请求恢复后完成回写")
    void testWaitingDataRecoveryCompletesSameCreditDecision() {
        CreditOutboxEvent waitingEvent = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(waitingEvent);
        RiskResult waiting = result("WAITING_DATA", "WAITING_DATA");
        waiting.setDecisionId(88L);
        waiting.setFinalFlag(false);
        when(riskService.evaluate(any())).thenReturn(waiting);

        decisionService.process(10L);

        verify(outboxService).markSubmitted(10L, 88L);
        verify(creditApplyService).applyRiskResult(1L, waiting);
        verify(outboxService, never()).saveDecision(any(), any());
        verify(outboxService, never()).markCompleted(any());
        verify(outboxService, never()).markRetry(any(), any());

        waitingEvent.setPublishStatus("PROCESSING");
        RiskResult recovered = result("PASS");
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(recovered);
        decisionService.process(10L);

        verify(outboxService).saveDecision(10L, recovered);
        verify(creditApplyService).applyRiskResult(1L, recovered);
        verify(outboxService).markCompleted(10L);
        verify(riskService, never()).evaluate(argThat(request -> !"CREDIT".equals(request.getSceneCode())));
    }

    @Test
    @DisplayName("技术失败转换为可重试状态且仅评估CREDIT请求")
    void testRiskTimeoutBecomesRetryableFailureAndOnlyEvaluatesCredit() {
        CreditOutboxEvent event = buildEvent("PENDING");
        when(outboxService.queryById(10L)).thenReturn(event);
        when(riskService.evaluate(any())).thenThrow(new ServiceException("timeout"));

        assertDoesNotThrow(() -> decisionService.process(10L));

        ArgumentCaptor<RiskResult> captor = ArgumentCaptor.forClass(RiskResult.class);
        verify(creditApplyService).applyRiskResult(eq(1L), captor.capture());
        ArgumentCaptor<RemoteRiskDecisionBo> request = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService).evaluate(request.capture());
        assertEquals("FAIL", captor.getValue().getProcessStatus());
        assertEquals("FAIL", captor.getValue().getRiskResult());
        assertFalse(captor.getValue().getFinalFlag());
        verify(outboxService).markRetry(eq(10L), contains("timeout"));
        assertEquals("CREDIT", request.getValue().getSceneCode());
        verify(riskService, never()).getDecision("FRAUD", "CA1");
    }

    @Test
    @DisplayName("已保存结果重放回写不再访问风险服务")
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
        verify(outboxService).markCompleted(10L);
    }

    @Test
    @DisplayName("补偿任务复用同一Outbox请求执行单场景评估")
    void testCompensationReusesSameCreditOutboxRequest() {
        CreditOutboxEvent event = buildEvent("RETRY");
        when(outboxService.listPending(50)).thenReturn(List.of(event));
        when(outboxService.queryById(10L)).thenReturn(event);
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(null);
        RiskResult reject = result("REJECT");
        when(riskService.evaluate(any())).thenReturn(reject);

        int count = decisionService.compensate(50);

        assertEquals(1, count);
        ArgumentCaptor<RemoteRiskDecisionBo> requests = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService).evaluate(requests.capture());
        verify(riskService).getDecision("CREDIT", "CA1");
        verify(riskService, never()).getDecision("FRAUD", "CA1");
        verify(riskService, never()).evaluate(argThat(request -> !"CREDIT".equals(request.getSceneCode())));
        assertEquals("CREDIT", requests.getValue().getSceneCode());
        verify(creditApplyService).applyRiskResult(eq(1L), any(RiskResult.class));
    }

    @Test
    @DisplayName("对账按原CREDIT请求号查询并幂等回写非pending结果")
    void testScheduledReconcileUsesOriginalCreditRequestId() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        when(creditApplyMapper.selectList(any())).thenReturn(List.of(apply));
        when(loanApplyMapper.selectList(any())).thenReturn(List.of());
        CreditApplyVersionMapper versionMapper = mock(CreditApplyVersionMapper.class);
        CreditApplyVersion version = new CreditApplyVersion();
        version.setApplyId(1L);
        version.setVersionNo(2);
        version.setRiskRequestId("CA1-V2");
        when(versionMapper.selectLatestByApplyId(1L)).thenReturn(version);
        ReflectionTestUtils.setField(decisionService, "creditApplyVersionMapper", versionMapper);
        RiskResult pass = result("PASS");
        pass.setRequestId("CA1-V2");
        when(riskService.getDecision("CREDIT", "CA1-V2")).thenReturn(pass);

        int recovered = decisionService.reconcile(100);

        assertEquals(1, recovered);
        verify(riskService).getDecision("CREDIT", "CA1-V2");
        verify(riskService, never()).getDecision("CREDIT", "CA1");
        verify(riskService, never()).getDecision("FRAUD", "CA1-V2");
        verify(riskService, never()).evaluate(any());
        verify(creditApplyService).applyRiskResult(1L, pass);
    }

    @Test
    @DisplayName("对账忽略pending结果并对版本化原请求号幂等回写")
    void testReconcileSkipsPendingCreditAndUsesVersionedRequest() {
        CreditApply pendingApply = new CreditApply();
        pendingApply.setApplyId(1L);
        pendingApply.setApplyNo("CA1");
        CreditApply recoveredApply = new CreditApply();
        recoveredApply.setApplyId(2L);
        recoveredApply.setApplyNo("CA2");
        when(creditApplyMapper.selectList(any())).thenReturn(List.of(pendingApply, recoveredApply));
        when(loanApplyMapper.selectList(any())).thenReturn(List.of());
        RiskResult pending = result("WAITING_DATA", "WAITING_DATA");
        when(riskService.getDecision("CREDIT", "CA1")).thenReturn(pending);
        RiskResult recovered = result("PASS");
        when(riskService.getDecision("CREDIT", "CA2")).thenReturn(recovered);

        int count = decisionService.reconcile(100);

        assertEquals(1, count);
        verify(creditApplyService, never()).applyRiskResult(eq(1L), any());
        verify(creditApplyService).applyRiskResult(2L, recovered);
        verify(riskService, never()).evaluate(any());
    }

    @Test
    @DisplayName("对账同时覆盖额度调整与处理中补件")
    void testReconcileCoversLimitAdjustAndProcessingSupplements() {
        when(creditApplyMapper.selectList(any())).thenReturn(List.of());
        when(loanApplyMapper.selectList(any())).thenReturn(List.of());
        CreditRiskActionMapper actionMapper = mock(CreditRiskActionMapper.class);
        CreditLimitAdjustService adjustService = mock(CreditLimitAdjustService.class);
        CreditInstallmentSupplementMapper supplementMapper = mock(CreditInstallmentSupplementMapper.class);
        InstallmentJourneyServiceImpl journeyService = mock(InstallmentJourneyServiceImpl.class);
        CreditRiskAction action = new CreditRiskAction();
        action.setCreditActionId(5L);
        action.setActionRequestId("LIM-1");
        action.setActionType(CreditLimitAdjustService.ACTION_TYPE);
        action.setActionStatus("PROCESSING");
        when(actionMapper.selectList(any())).thenReturn(List.of(action));
        RiskResult limitResult = result("PASS");
        limitResult.setRequestId("LIM-1");
        when(riskService.getDecision("LIMIT_ADJUST", "LIM-1")).thenReturn(limitResult);
        CreditInstallmentSupplement supplement = new CreditInstallmentSupplement();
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
        ReflectionTestUtils.setField(decisionService, "creditRiskActionMapper", actionMapper);
        ReflectionTestUtils.setField(decisionService, "creditLimitAdjustService", adjustService);
        ReflectionTestUtils.setField(decisionService, "creditInstallmentSupplementMapper", supplementMapper);
        ReflectionTestUtils.setField(decisionService, "installmentJourneyService", journeyService);

        int recovered = decisionService.reconcile(100);

        assertEquals(2, recovered);
        verify(adjustService).applyRiskResult("LIM-1", limitResult);
        verify(journeyService).getSupplement("MO1", "CA1", 2L, "SUP-1");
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
