package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.LoanApplyBo;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IApproveLogService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.service.impl.LoanApplyServiceImpl;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 用信风险路由、恢复及放款前独立校验测试。
 */
@ExtendWith(MockitoExtension.class)
class LoanApplyServiceImplTest {

    @Mock
    private LoanApplyMapper applyMapper;
    @Mock
    private LoanContractMapper loanContractMapper;
    @Mock
    private RepayScheduleMapper scheduleMapper;
    @Mock
    private CreditProductMapper productMapper;
    @Mock
    private ICreditLineService lineService;
    @Mock
    private RepayPlanEngine repayPlanEngine;
    @Mock
    private RiskService riskService;
    @Mock
    private RiskDecisionRequestFactory requestFactory;
    @Mock
    private CreditLineMapper lineMapper;
    @Mock
    private CreditContractMapper creditContractMapper;
    @Mock
    private IApproveLogService approveLogService;
    @Mock
    private ICreditOutboxEventService outboxEventService;
    @Mock
    private com.folypay.credit.notify.MallNotifyService mallNotifyService;
    @Mock
    private CreditFlowChainExecutor flowChainExecutor;
    @Mock
    private IBizStatusLogService bizStatusLogService;
    @Mock
    private IPaymentApplicationService paymentApplicationService;

    private LoanApplyServiceImpl applyService;

    @BeforeEach
    void setup() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
            LoanApply.class);
        applyService = new LoanApplyServiceImpl(applyMapper, loanContractMapper, scheduleMapper, productMapper,
            lineService, repayPlanEngine, riskService, requestFactory, lineMapper, creditContractMapper,
            approveLogService, outboxEventService, mallNotifyService, flowChainExecutor, bizStatusLogService,
            paymentApplicationService);
        lenient().when(applyMapper.update(isNull(), any())).thenReturn(1);
        lenient().when(flowChainExecutor.execute(anyString(), any(CreditFlowContext.class))).thenAnswer(invocation -> {
            CreditFlowContext context = invocation.getArgument(1);
            if (CreditFlowChainExecutor.DISBURSE_CHAIN.equals(invocation.getArgument(0))) {
                lineService.occupy(context.getLoanApply().getLineId(), context.getLoanApply().getLoanAmount(),
                    "用信放款", "LOAN", context.getLoanApply().getApplyNo());
                context.setResult(repayPlanEngine.generate(context.getLoanContract(),
                    context.getProduct().getTaxRate(), context.getProduct().getFeeRate()));
            }
            return context;
        });
    }

    private LoanApply buildApply(String status) {
        LoanApply apply = new LoanApply();
        apply.setLoanApplyId(1L);
        apply.setApplyNo("LA001");
        apply.setLineId(3L);
        apply.setLoanAmount(new BigDecimal("10000"));
        apply.setCurrency("MXN");
        apply.setCustomerId(11L);
        apply.setProductId(22L);
        apply.setCreditContractId(33L);
        apply.setRepayMethod("EQUAL_INSTALLMENT");
        apply.setInterestRate(new BigDecimal("0.12"));
        apply.setLoanTerm(12);
        apply.setBizStatus(status);
        return apply;
    }

    private RiskResult riskResult(String route, boolean finalFlag) {
        RiskResult result = new RiskResult();
        result.setDecisionId(88L);
        result.setRequestId("LA001");
        result.setProcessStatus("SUCCESS");
        result.setRiskResult(route);
        result.setFinalFlag(finalFlag);
        result.setScore(new BigDecimal("670"));
        result.setReasons(List.of("L001"));
        return result;
    }

    private void storeFinalPass(LoanApply apply) {
        apply.setRiskDecisionId(88L);
        apply.setRiskScore(670);
        apply.setRiskResult("PASS");
        apply.setRiskProcessStatus("SUCCESS");
        apply.setRiskFinalFlag("Y");
        apply.setRiskReasonSummary("L001");
        apply.setApproveTime(LocalDateTime.now());
        apply.setRiskDecisionExpireTime(LocalDateTime.now().plusMinutes(30));
        apply.setApprovedAmount(apply.getLoanAmount());
        apply.setApprovedTerm(apply.getLoanTerm());
        apply.setApprovedRate(apply.getInterestRate());
    }

    private CreditLine stubValidLine() {
        CreditLine line = new CreditLine();
        line.setLineId(3L);
        line.setCreditContractId(33L);
        line.setCustomerId(11L);
        line.setProductId(22L);
        line.setCurrency("MXN");
        line.setAvailableAmount(new BigDecimal("12000"));
        line.setBizStatus("NORMAL");
        when(lineMapper.selectById(3L)).thenReturn(line);
        return line;
    }

    private CreditLine stubValidBusiness() {
        CreditLine line = stubValidLine();
        CreditContract contract = new CreditContract();
        contract.setContractId(33L);
        contract.setCustomerId(11L);
        contract.setProductId(22L);
        contract.setCurrency("MXN");
        contract.setBizStatus("EFFECTIVE");
        when(creditContractMapper.selectById(33L)).thenReturn(contract);
        CreditProduct product = new CreditProduct();
        product.setProductId(22L);
        product.setBizStatus("ON_SHELF");
        product.setCurrency("MXN");
        product.setMinAmount(new BigDecimal("1000"));
        product.setMaxAmount(new BigDecimal("20000"));
        product.setMinTerm(1);
        product.setMaxTerm(24);
        product.setInterestRate(new BigDecimal("0.12"));
        product.setTaxRate(BigDecimal.ZERO);
        product.setFeeRate(BigDecimal.ZERO);
        when(productMapper.selectById(22L)).thenReturn(product);
        return line;
    }

    private void stubRiskEvaluation(RiskResult result) {
        when(requestFactory.loanSnapshot(any())).thenReturn(new RemoteRiskDecisionBo());
        when(riskService.evaluate(any())).thenReturn(result);
    }

    @Test
    void testApprovePassRoutesToDisburseWithoutLoanOrLineSideEffects() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        stubValidBusiness();
        stubRiskEvaluation(riskResult("PASS", true));
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);

        assertEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), apply.getBizStatus());
        assertEquals(88L, apply.getRiskDecisionId());
        verify(flowChainExecutor).execute(eq(CreditFlowChainExecutor.LOAN_CHAIN), any(CreditFlowContext.class));
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
    }

    @Test
    void testApprovePendingRiskResponseKeepsProcessingAndRegistersOutbox() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        stubRiskEvaluation(riskResult("PASS", false));
        RiskResult pending = new RiskResult();
        pending.setDecisionId(88L);
        pending.setRequestId("LA001");
        pending.setProcessStatus("PENDING");
        pending.setFinalFlag(false);
        when(riskService.evaluate(any())).thenReturn(pending);
        com.folypay.credit.domain.CreditOutboxEvent outbox = new com.folypay.credit.domain.CreditOutboxEvent();
        outbox.setOutboxId(55L);
        when(outboxEventService.enqueueDecisionRequest(any(), eq("LOAN"), eq("1"))).thenReturn(outbox);
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);

        assertEquals(LoanBizStatusEnum.APPLYING.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.PROCESSING.getCode(), apply.getProcessStatus());
        assertEquals(88L, apply.getRiskDecisionId());
        verify(outboxEventService).enqueueDecisionRequest(any(), eq("LOAN"), eq("1"));
        verify(outboxEventService).markSubmitted(55L, 88L);
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
    }

    @Test
    void testApproveRejectHasNoLoanOrLineSideEffects() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        stubRiskEvaluation(riskResult("REJECT", true));
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);

        assertEquals(LoanBizStatusEnum.REJECTED.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus());
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANUAL", "SUPPLEMENT"})
    void testApproveIntermediateRoutesRemainApplying(String route) {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        stubRiskEvaluation(riskResult(route, false));
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);

        assertEquals(LoanBizStatusEnum.APPLYING.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.PROCESSING.getCode(), apply.getProcessStatus());
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
    }

    @Test
    void testApproveTechnicalFailureIsRetryableWithoutSideEffects() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(requestFactory.loanSnapshot(any())).thenReturn(new RemoteRiskDecisionBo());
        when(riskService.evaluate(any())).thenThrow(new ServiceException("timeout"));
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);

        assertEquals(LoanBizStatusEnum.APPLYING.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.FAIL.getCode(), apply.getProcessStatus());
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
    }

    @Test
    void testApproveTechnicalFailureTruncatesLongRemoteMessage() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(requestFactory.loanSnapshot(any())).thenReturn(new RemoteRiskDecisionBo());
        when(riskService.evaluate(any())).thenThrow(new ServiceException("x".repeat(900)));
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);

        ArgumentCaptor<String> opinion = ArgumentCaptor.forClass(String.class);
        verify(approveLogService).recordRisk(eq("LOAN"), eq(1L), eq("LA001"), eq("LOAN_RISK"),
            any(), eq("RISK_FAIL"), opinion.capture(), any());
        assertTrue(opinion.getValue().length() <= 500);
        assertEquals(ProcessStatusEnum.FAIL.getCode(), apply.getProcessStatus());
    }

    @Test
    void testApproveRejectTruncatesApproveOpinionToColumnLength() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        RiskResult result = riskResult("REJECT", true);
        result.setReasons(List.of("R".repeat(800)));
        stubRiskEvaluation(result);
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);

        assertEquals(LoanBizStatusEnum.REJECTED.getCode(), apply.getBizStatus());
        assertEquals(500, apply.getApproveOpinion().length());
    }

    @Test
    void testRecoveryUsesOriginalDecisionAndDoesNotEvaluateAgain() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        apply.setRiskDecisionId(88L);
        apply.setProcessStatus("FAIL");
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(riskService.getDecision("LOAN", "LA001")).thenReturn(riskResult("PASS", true));
        stubValidBusiness();
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);
        applyService.applyRiskResult(1L, riskResult("PASS", true));

        verify(riskService).getDecision("LOAN", "LA001");
        verify(riskService, never()).evaluate(any());
        verify(approveLogService, times(1)).recordRisk(any(), any(), any(), any(), any(), any(), any(), any());
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
    }

    @Test
    void testDisburseCreatesUnifiedPaymentWithoutDirectAccountingSideEffects() {
        LoanApply apply = buildApply(LoanBizStatusEnum.TO_DISBURSE.getCode());
        storeFinalPass(apply);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        stubValidBusiness();
        when(paymentApplicationService.getByBusinessRequest("DISBURSEMENT", "LA001")).thenReturn(null);
        CreditPaymentOrderVo created = new CreditPaymentOrderVo();
        created.setPaymentOrderId(99L);
        created.setStatus("PROCESSING");
        created.setLocalPostingStatus("NONE");
        when(paymentApplicationService.create(any())).thenReturn(created);

        applyService.disburse(1L);

        verify(paymentApplicationService).create(argThat(item -> "DISBURSEMENT".equals(item.getPaymentType())
            && "LA001".equals(item.getBusinessRequestNo())
            && new BigDecimal("10000").compareTo(item.getAmount()) == 0
            && "MXN".equals(item.getCurrency())));
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
        verify(scheduleMapper, never()).insert(any(RepaySchedule.class));
        assertEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.PROCESSING.getCode(), apply.getProcessStatus());
    }

    @Test
    void testDisburseStopsWhenLineFrozenAfterRiskPass() {
        LoanApply apply = buildApply(LoanBizStatusEnum.TO_DISBURSE.getCode());
        storeFinalPass(apply);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditLine line = stubValidLine();
        line.setBizStatus("FROZEN");

        ServiceException error = assertThrows(ServiceException.class, () -> applyService.disburse(1L));

        assertTrue(error.getMessage().contains("额度状态"));
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
        verify(approveLogService).recordIndependent(any(), any(), any(), eq("DISBURSE_PRECHECK"),
            any(), eq("DISBURSE_BLOCK"), contains("额度状态"), eq(88L));
    }

    @Test
    void testDisburseStopsWhenLineCustomerOrContractMismatch() {
        LoanApply apply = buildApply(LoanBizStatusEnum.TO_DISBURSE.getCode());
        storeFinalPass(apply);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditLine line = stubValidLine();
        line.setCustomerId(999L);

        ServiceException error = assertThrows(ServiceException.class, () -> applyService.disburse(1L));

        assertTrue(error.getMessage().contains("不一致"));
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
    }

    @Test
    void testFixedSnapshotReusedWhenDataChangesDuringDecision() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        RemoteRiskDecisionBo first = new RemoteRiskDecisionBo();
        first.setRequestId("LA001");
        first.getContextSnapshot().put("marker", "first-snapshot");
        RemoteRiskDecisionBo changed = new RemoteRiskDecisionBo();
        changed.setRequestId("LA001");
        changed.getContextSnapshot().put("marker", "changed-after-start");
        when(requestFactory.loanSnapshot(any())).thenReturn(first, changed);
        when(riskService.evaluate(any())).thenThrow(new ServiceException("timeout"))
            .thenReturn(riskResult("PASS", true));
        stubValidBusiness();
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);

        applyService.approve(bo);

        assertEquals(ProcessStatusEnum.FAIL.getCode(), apply.getProcessStatus());
        assertNotNull(apply.getRiskSnapshot());
        assertNotNull(apply.getRiskSnapshotHash());
        assertEquals(64, apply.getRiskSnapshotHash().length());
        String firstSnapshot = apply.getRiskSnapshot();
        assertTrue(firstSnapshot.contains("first-snapshot"));

        applyService.approve(bo);

        assertEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), apply.getBizStatus());
        assertEquals(firstSnapshot, apply.getRiskSnapshot());
        ArgumentCaptor<RemoteRiskDecisionBo> requests = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService, times(2)).evaluate(requests.capture());
        assertEquals("first-snapshot", requests.getAllValues().get(0).getContextSnapshot().get("marker"));
        assertEquals("first-snapshot", requests.getAllValues().get(1).getContextSnapshot().get("marker"));
        verify(requestFactory, times(1)).loanSnapshot(any());
    }

    @Test
    void testDisburseBlockedWhenDecisionExpired() {
        LoanApply apply = buildApply(LoanBizStatusEnum.TO_DISBURSE.getCode());
        storeFinalPass(apply);
        apply.setRiskDecisionExpireTime(LocalDateTime.now().minusMinutes(1));
        when(applyMapper.selectById(1L)).thenReturn(apply);

        ServiceException error = assertThrows(ServiceException.class, () -> applyService.disburse(1L));

        assertTrue(error.getMessage().contains("风险决策已过期"));
        verify(paymentApplicationService, never()).create(any());
        verify(approveLogService).recordIndependent(any(), any(), any(), eq("DISBURSE_PRECHECK"),
            any(), eq("DISBURSE_BLOCK"), contains("过期"), eq(88L));
    }

    @Test
    void testDisburseBlockedWhenApprovedConditionsDiffer() {
        LoanApply amountChanged = buildApply(LoanBizStatusEnum.TO_DISBURSE.getCode());
        storeFinalPass(amountChanged);
        amountChanged.setLoanAmount(new BigDecimal("9000"));
        when(applyMapper.selectById(1L)).thenReturn(amountChanged);
        ServiceException amountError = assertThrows(ServiceException.class, () -> applyService.disburse(1L));
        assertTrue(amountError.getMessage().contains("金额") && amountError.getMessage().contains("不一致"));

        LoanApply termChanged = buildApply(LoanBizStatusEnum.TO_DISBURSE.getCode());
        storeFinalPass(termChanged);
        termChanged.setLoanTerm(24);
        when(applyMapper.selectById(1L)).thenReturn(termChanged);
        ServiceException termError = assertThrows(ServiceException.class, () -> applyService.disburse(1L));
        assertTrue(termError.getMessage().contains("期限") && termError.getMessage().contains("不一致"));

        LoanApply rateChanged = buildApply(LoanBizStatusEnum.TO_DISBURSE.getCode());
        storeFinalPass(rateChanged);
        rateChanged.setInterestRate(new BigDecimal("0.18"));
        when(applyMapper.selectById(1L)).thenReturn(rateChanged);
        ServiceException rateError = assertThrows(ServiceException.class, () -> applyService.disburse(1L));
        assertTrue(rateError.getMessage().contains("利率") && rateError.getMessage().contains("不一致"));

        verify(paymentApplicationService, never()).create(any());
        verify(approveLogService, times(3)).recordIndependent(any(), any(), any(), eq("DISBURSE_PRECHECK"),
            any(), eq("DISBURSE_BLOCK"), contains("不一致"), eq(88L));
    }

    @Test
    void testDisburseWhenNotToDisburse() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        assertThrows(ServiceException.class, () -> applyService.disburse(1L));
    }
}
