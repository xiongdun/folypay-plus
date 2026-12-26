package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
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
import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.domain.vo.LoanApplyVo;
import com.folypay.credit.domain.vo.LoanContractVo;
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
import com.folypay.credit.notify.MallNotifyService;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 商城用信自动放款、幂等和结果恢复测试。 */
@ExtendWith(MockitoExtension.class)
class MallLoanApplyServiceImplTest {

    @Mock private LoanApplyMapper applyMapper;
    @Mock private LoanContractMapper loanContractMapper;
    @Mock private RepayScheduleMapper scheduleMapper;
    @Mock private CreditProductMapper productMapper;
    @Mock private ICreditLineService lineService;
    @Mock private RepayPlanEngine repayPlanEngine;
    @Mock private RiskService riskService;
    @Mock private RiskDecisionRequestFactory requestFactory;
    @Mock private CreditLineMapper lineMapper;
    @Mock private CreditContractMapper creditContractMapper;
    @Mock private IApproveLogService approveLogService;
    @Mock private ICreditOutboxEventService outboxEventService;
    @Mock private MallNotifyService mallNotifyService;
    @Mock private CreditFlowChainExecutor flowChainExecutor;
    @Mock private IBizStatusLogService bizStatusLogService;
    @Mock private LambdaCrudChainWrapper<LoanApply, LoanApplyVo> applyQuery;
    @Mock private LambdaCrudChainWrapper<CreditContract, CreditContractVo> contractQuery;
    @Mock private LambdaCrudChainWrapper<CreditLine, CreditLineVo> lineQuery;
    @Mock private LambdaCrudChainWrapper<LoanContract, LoanContractVo> loanContractQuery;
    @Mock private IPaymentApplicationService paymentApplicationService;

    private LoanApplyServiceImpl service;

    @BeforeEach
    void setup() {
        initTable(LoanApply.class);
        initTable(CreditContract.class);
        initTable(CreditLine.class);
        initTable(LoanContract.class);
        service = new LoanApplyServiceImpl(applyMapper, loanContractMapper, scheduleMapper, productMapper,
            lineService, repayPlanEngine, riskService, requestFactory, lineMapper, creditContractMapper,
            approveLogService, outboxEventService, mallNotifyService, flowChainExecutor, bizStatusLogService,
            paymentApplicationService);
        lenient().when(applyMapper.lambda()).thenReturn(applyQuery);
        lenient().when(creditContractMapper.lambda()).thenReturn(contractQuery);
        lenient().when(lineMapper.lambda()).thenReturn(lineQuery);
        lenient().when(loanContractMapper.lambda()).thenReturn(loanContractQuery);
        lenient().when(applyQuery.eq(any(), any())).thenReturn(applyQuery);
        lenient().when(contractQuery.eq(any(), any())).thenReturn(contractQuery);
        lenient().when(lineQuery.eq(any(), any())).thenReturn(lineQuery);
        lenient().when(loanContractQuery.eq(any(), any())).thenReturn(loanContractQuery);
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

    private static void initTable(Class<?> type) {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""), type);
    }

    private RemoteLoanApplyBo request() {
        RemoteLoanApplyBo request = new RemoteLoanApplyBo();
        request.setCreditContractNo("CC1");
        request.setMallOrderNo("MO1");
        request.setLoanRequestId("LRMO1");
        request.setLoanAmount(new BigDecimal("10000"));
        request.setTerm(12);
        return request;
    }

    private RiskResult risk(String route, boolean finalFlag) {
        RiskResult result = new RiskResult();
        result.setDecisionId(88L);
        result.setRequestId("LA1");
        result.setProcessStatus("SUCCESS");
        result.setRiskResult(route);
        result.setFinalFlag(finalFlag);
        result.setReasons(List.of("L001"));
        return result;
    }

    private CreditContract contract() {
        CreditContract contract = new CreditContract();
        contract.setContractId(33L);
        contract.setContractNo("CC1");
        contract.setCustomerId(11L);
        contract.setProductId(22L);
        contract.setCurrency("MXN");
        contract.setInterestRate(new BigDecimal("0.12"));
        contract.setBizStatus("EFFECTIVE");
        return contract;
    }

    private CreditLine line() {
        CreditLine line = new CreditLine();
        line.setLineId(3L);
        line.setCreditContractId(33L);
        line.setCustomerId(11L);
        line.setProductId(22L);
        line.setCurrency("MXN");
        line.setAvailableAmount(new BigDecimal("12000"));
        line.setBizStatus("NORMAL");
        return line;
    }

    private CreditProduct product() {
        CreditProduct product = new CreditProduct();
        product.setProductId(22L);
        product.setRepayMethod("EQUAL_INSTALLMENT");
        product.setInterestRate(new BigDecimal("0.12"));
        product.setCurrency("MXN");
        product.setBizStatus("ON_SHELF");
        product.setMinAmount(new BigDecimal("1000"));
        product.setMaxAmount(new BigDecimal("20000"));
        product.setMinTerm(1);
        product.setMaxTerm(24);
        product.setTaxRate(BigDecimal.ZERO);
        product.setFeeRate(BigDecimal.ZERO);
        return product;
    }

    private LoanApply stubNewApply(RiskResult riskResult) {
        CreditContract contract = contract();
        CreditLine line = line();
        CreditProduct product = product();
        when(contractQuery.one()).thenReturn(contract);
        when(lineQuery.one()).thenReturn(line);
        when(productMapper.selectById(22L)).thenReturn(product);
        lenient().when(creditContractMapper.selectById(33L)).thenReturn(contract);
        lenient().when(lineMapper.selectById(3L)).thenReturn(line);
        when(requestFactory.loanSnapshot(any())).thenReturn(new RemoteRiskDecisionBo());
        when(riskService.evaluate(any())).thenReturn(riskResult);
        when(applyMapper.insert(any(LoanApply.class))).thenAnswer(invocation -> {
            LoanApply apply = invocation.getArgument(0);
            apply.setLoanApplyId(1L);
            apply.setApplyNo("LA1");
            when(applyMapper.selectById(1L)).thenReturn(apply);
            return 1;
        });
        RepayPlanResult plan = new RepayPlanResult();
        plan.setSchedules(List.of(new RepaySchedule()));
        plan.setTotalInterest(BigDecimal.TEN);
        plan.setTotalTax(BigDecimal.ONE);
        plan.setTotalAmount(new BigDecimal("10011"));
        lenient().when(repayPlanEngine.generate(any(), any(), any())).thenReturn(plan);
        lenient().when(loanContractMapper.insert(any(LoanContract.class))).thenAnswer(invocation -> {
            LoanContract saved = invocation.getArgument(0);
            saved.setLoanContractId(5L);
            when(loanContractQuery.one()).thenReturn(saved);
            return 1;
        });
        LoanApply apply = new LoanApply();
        apply.setLoanApplyId(1L);
        return apply;
    }

    @Test
    void finalPassAutomaticallyCreatesPaymentWithoutDirectBillSideEffects() {
        stubNewApply(risk("PASS", true));
        when(paymentApplicationService.getByBusinessRequest("DISBURSEMENT", "LRMO1")).thenReturn(null);
        CreditPaymentOrderVo created = new CreditPaymentOrderVo();
        created.setPaymentOrderId(99L);
        created.setStatus("PROCESSING");
        when(paymentApplicationService.create(any())).thenReturn(created);

        RemoteLoanApplyVo result = service.applyLoan(request());

        assertEquals("ACCEPTED", result.getStatus());
        assertNull(result.getBillNo());
        assertFalse(result.getDuplicated());
        verify(paymentApplicationService).create(argThat(item -> "LRMO1".equals(item.getBusinessRequestNo())
            && "LA1".equals(item.getBusinessNo())
            && new BigDecimal("10000").compareTo(item.getAmount()) == 0));
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
        verify(scheduleMapper, never()).insert(any(RepaySchedule.class));
    }

    @Test
    void intermediateRiskResultDoesNotOccupyOrCreateBill() {
        stubNewApply(risk("MANUAL", false));

        RemoteLoanApplyVo result = service.applyLoan(request());

        assertEquals("ACCEPTED", result.getStatus());
        assertNull(result.getBillNo());
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
    }

    @Test
    void finalRejectIsReturnedAndNotifiedWithoutLoanSideEffects() {
        stubNewApply(risk("REJECT", true));

        RemoteLoanApplyVo result = service.applyLoan(request());

        assertEquals("REJECTED", result.getStatus());
        assertNull(result.getBillNo());
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
        verify(mallNotifyService).notifyLoanResult(any(), isNull(), eq("REJECTED"), anyString());
    }

    @Test
    void duplicateDisbursedRequestReturnsOriginalBillWithoutNewSideEffects() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.DISBURSED.getCode());
        when(applyQuery.one()).thenReturn(existing);
        when(creditContractMapper.selectById(33L)).thenReturn(contract());
        LoanContract loanContract = new LoanContract();
        loanContract.setBillNo("LN1");
        when(loanContractQuery.one()).thenReturn(loanContract);

        RemoteLoanApplyVo result = service.applyLoan(request());

        assertEquals("SUCCESS", result.getStatus());
        assertEquals("LN1", result.getBillNo());
        assertTrue(result.getDuplicated());
        verify(applyMapper, never()).insert(any(LoanApply.class));
        verify(riskService, never()).evaluate(any());
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
    }

    @Test
    void repeatedRequestWithDifferentAmountIsRejected() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.APPLYING.getCode());
        when(applyQuery.one()).thenReturn(existing);
        RemoteLoanApplyBo changed = request();
        changed.setLoanAmount(new BigDecimal("9000"));

        ServiceException error = assertThrows(ServiceException.class, () -> service.applyLoan(changed));

        assertTrue(error.getMessage().contains("不一致"));
        verify(applyMapper, never()).insert(any(LoanApply.class));
    }

    @Test
    void paymentCreateFailureLeavesRetryableStateWithoutLoanFacts() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.TO_DISBURSE.getCode());
        storeFinalPass(existing);
        when(applyQuery.one()).thenReturn(existing);
        when(applyMapper.selectById(1L)).thenReturn(existing);
        when(creditContractMapper.selectById(33L)).thenReturn(contract());
        when(lineMapper.selectById(3L)).thenReturn(line());
        when(productMapper.selectById(22L)).thenReturn(product());
        // 支付创建失败发生在旧的本地放款链之前，不能再触达任何借据/额度副作用。
        when(paymentApplicationService.getByBusinessRequest("DISBURSEMENT", "LRMO1")).thenReturn(null);
        when(paymentApplicationService.create(any())).thenThrow(new ServiceException("支付渠道未配置"));

        RemoteLoanApplyVo result = service.applyLoan(request());

        assertEquals("ACCEPTED", result.getStatus());
        verify(paymentApplicationService).create(any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
        verify(scheduleMapper, never()).insert(any(RepaySchedule.class));
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(mallNotifyService, never()).notifyLoanResult(any(), any(), eq("SUCCESS"), any());
        assertNotEquals(LoanBizStatusEnum.DISBURSED.getCode(), existing.getBizStatus());
    }

    @Test
    void repeatedRequestRetriesFailedRiskEvaluationUsingSameApply() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.APPLYING.getCode());
        existing.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        when(applyQuery.one()).thenReturn(existing);
        when(applyMapper.selectById(1L)).thenReturn(existing);
        when(creditContractMapper.selectById(33L)).thenReturn(contract());
        when(lineMapper.selectById(3L)).thenReturn(line());
        when(productMapper.selectById(22L)).thenReturn(product());
        when(requestFactory.loanSnapshot(any())).thenReturn(new RemoteRiskDecisionBo());
        when(riskService.getDecision("LOAN", "LA1")).thenReturn(null);
        when(riskService.evaluate(any())).thenReturn(risk("PASS", true));
        when(paymentApplicationService.getByBusinessRequest("DISBURSEMENT", "LRMO1")).thenReturn(null);
        CreditPaymentOrderVo created = new CreditPaymentOrderVo();
        created.setPaymentOrderId(99L);
        created.setStatus("PROCESSING");
        when(paymentApplicationService.create(any())).thenReturn(created);

        RemoteLoanApplyVo result = service.applyLoan(request());

        assertEquals("ACCEPTED", result.getStatus());
        verify(riskService).evaluate(any());
        verify(riskService).getDecision("LOAN", "LA1");
        verify(paymentApplicationService).create(any());
        verify(applyMapper, never()).insert(any(LoanApply.class));
    }

    @Test
    void retryReusesFinalRiskDecisionAfterBusinessDataRepair() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.APPLYING.getCode());
        existing.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        existing.setRiskDecisionId(88L);
        existing.setRiskProcessStatus("SUCCESS");
        existing.setRiskResult("PASS");
        existing.setRiskFinalFlag("Y");
        existing.setRiskReasonSummary("L001");
        existing.setApproveOpinion("额度账户不在有效期内");
        when(applyQuery.one()).thenReturn(existing);
        when(applyMapper.selectById(1L)).thenReturn(existing);
        when(creditContractMapper.selectById(33L)).thenReturn(contract());
        when(lineMapper.selectById(3L)).thenReturn(line());
        when(productMapper.selectById(22L)).thenReturn(product());
        when(riskService.getDecision("LOAN", "LA1")).thenReturn(risk("PASS", true));
        when(paymentApplicationService.getByBusinessRequest("DISBURSEMENT", "LRMO1")).thenReturn(null);
        CreditPaymentOrderVo created = new CreditPaymentOrderVo();
        created.setPaymentOrderId(99L);
        created.setStatus("PROCESSING");
        when(paymentApplicationService.create(any())).thenReturn(created);

        RemoteLoanApplyVo result = service.applyLoan(request());

        assertEquals("ACCEPTED", result.getStatus());
        verify(riskService).getDecision("LOAN", "LA1");
        verify(riskService, never()).evaluate(any());
        verify(requestFactory, never()).loanSnapshot(any());
        verify(paymentApplicationService).create(any());
    }

    @Test
    void failedRiskRetryExposesTechnicalReasonToMall() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.APPLYING.getCode());
        existing.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        when(applyQuery.one()).thenReturn(existing);
        when(applyMapper.selectById(1L)).thenReturn(existing);
        when(creditContractMapper.selectById(33L)).thenReturn(contract());
        when(requestFactory.loanSnapshot(any())).thenReturn(new RemoteRiskDecisionBo());
        when(riskService.evaluate(any())).thenThrow(new ServiceException("风控远程调用失败"));

        RemoteLoanApplyVo result = service.applyLoan(request());

        assertEquals("ACCEPTED", result.getStatus());
        assertEquals("风控远程调用失败", result.getMessage());
        assertEquals(ProcessStatusEnum.FAIL.getCode(), result.getProcessStatus());
    }

    @Test
    void expiredLineValidationReasonExposedToMall() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.APPLYING.getCode());
        CreditLine expiredLine = line();
        expiredLine.setExpireDate(LocalDateTime.now().minusMinutes(1));
        when(applyMapper.selectById(1L)).thenReturn(existing);
        when(lineMapper.selectById(3L)).thenReturn(expiredLine);
        when(loanContractQuery.one()).thenReturn(null);

        service.applyRiskResult(1L, risk("PASS", true));

        assertEquals(ProcessStatusEnum.FAIL.getCode(), existing.getProcessStatus());
        assertEquals(LoanBizStatusEnum.APPLYING.getCode(), existing.getBizStatus());
        assertEquals("额度账户不在有效期内", existing.getApproveOpinion());
        when(applyQuery.one()).thenReturn(existing);
        RemoteLoanApplyVo result = service.getLoanApply("MO1", "LRMO1");
        assertEquals("ACCEPTED", result.getStatus());
        assertEquals("额度账户不在有效期内", result.getMessage());
    }

    @Test
    void finalRiskRecoveryCreatesPaymentWithoutDirectLoanSideEffects() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(existing);
        when(creditContractMapper.selectById(33L)).thenReturn(contract());
        when(lineMapper.selectById(3L)).thenReturn(line());
        when(productMapper.selectById(22L)).thenReturn(product());
        when(paymentApplicationService.getByBusinessRequest("DISBURSEMENT", "LRMO1")).thenReturn(null);
        CreditPaymentOrderVo created = new CreditPaymentOrderVo();
        created.setPaymentOrderId(99L);
        created.setStatus("PROCESSING");
        when(paymentApplicationService.create(any())).thenReturn(created);

        service.applyRiskResult(1L, risk("PASS", true));

        verify(paymentApplicationService).create(any());
        verify(lineService, never()).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper, never()).insert(any(LoanContract.class));
        assertNotEquals(LoanBizStatusEnum.DISBURSED.getCode(), existing.getBizStatus());
    }

    @Test
    void readOnlyQueryReturnsCurrentSuccessFact() {
        LoanApply existing = buildExisting(LoanBizStatusEnum.DISBURSED.getCode());
        when(applyQuery.one()).thenReturn(existing);
        LoanContract contract = new LoanContract();
        contract.setBillNo("LN-QUERY");
        when(loanContractQuery.one()).thenReturn(contract);

        RemoteLoanApplyVo result = service.getLoanApply("MO1", "LRMO1");

        assertEquals("SUCCESS", result.getStatus());
        assertEquals("LN-QUERY", result.getBillNo());
        verify(applyMapper, never()).insert(any(LoanApply.class));
        verify(riskService, never()).evaluate(any());
    }

    private LoanApply buildExisting(String status) {
        LoanApply apply = new LoanApply();
        apply.setLoanApplyId(1L);
        apply.setApplyNo("LA1");
        apply.setCreditContractId(33L);
        apply.setLineId(3L);
        apply.setCustomerId(11L);
        apply.setProductId(22L);
        apply.setLoanAmount(new BigDecimal("10000"));
        apply.setCurrency("MXN");
        apply.setLoanTerm(12);
        apply.setRepayMethod("EQUAL_INSTALLMENT");
        apply.setInterestRate(new BigDecimal("0.12"));
        apply.setApplyChannel("MALL");
        apply.setPartnerReqNo("MO1");
        apply.setLoanRequestId("LRMO1");
        apply.setBizStatus(status);
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        return apply;
    }

    private void storeFinalPass(LoanApply apply) {
        apply.setRiskDecisionId(88L);
        apply.setRiskResult("PASS");
        apply.setRiskProcessStatus("SUCCESS");
        apply.setRiskFinalFlag("Y");
        apply.setApproveTime(LocalDateTime.now());
        apply.setRiskDecisionExpireTime(LocalDateTime.now().plusMinutes(30));
        apply.setApprovedAmount(apply.getLoanAmount());
        apply.setApprovedTerm(apply.getLoanTerm());
        apply.setApprovedRate(apply.getInterestRate());
    }
}
