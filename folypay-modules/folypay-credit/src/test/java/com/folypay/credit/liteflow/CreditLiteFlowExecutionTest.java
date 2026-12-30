package com.folypay.credit.liteflow;

import com.folypay.credit.core.PaymentService;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.WriteOffEngine;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.liteflow.credit.BuroComponent;
import com.folypay.credit.liteflow.credit.KycComponent;
import com.folypay.credit.liteflow.credit.OcrComponent;
import com.folypay.credit.liteflow.disburse.AccountCheckComponent;
import com.folypay.credit.liteflow.disburse.LineOccupyComponent;
import com.folypay.credit.liteflow.disburse.PaymentComponent;
import com.folypay.credit.liteflow.disburse.RepayPlanComponent;
import com.folypay.credit.liteflow.loan.LineCheckComponent;
import com.folypay.credit.liteflow.loan.LoanRateComponent;
import com.folypay.credit.liteflow.postloan.CollectionComponent;
import com.folypay.credit.liteflow.postloan.OverdueComponent;
import com.folypay.credit.liteflow.repay.LineReleaseComponent;
import com.folypay.credit.liteflow.repay.RepayChannelComponent;
import com.folypay.credit.liteflow.repay.SettleComponent;
import com.folypay.credit.liteflow.repay.WriteOffComponent;
import com.folypay.credit.service.ICreditLineService;
import com.yomahub.liteflow.core.FlowExecutor;
import com.yomahub.liteflow.flow.FlowBus;
import com.yomahub.liteflow.flow.LiteflowResponse;
import com.yomahub.liteflow.property.LiteflowConfig;
import com.yomahub.liteflow.spi.spring.SpringAware;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 使用真实 FlowExecutor 和全部保留节点执行七条 credit 业务链。 */
class CreditLiteFlowExecutionTest {

    private static PaymentService paymentService;
    private static ICreditLineService lineService;
    private static FlowExecutor flowExecutor;

    @BeforeAll
    static void startEngine() {
        LiteflowConfig config = new LiteflowConfig();
        config.setRuleSource("classpath:liteflow/credit-chain.el.xml");
        config.setEnableMonitorFile(false);
        config.setPrintBanner(false);
        config.setPrintExecutionLog(false);
        StaticApplicationContext applicationContext = new StaticApplicationContext();
        applicationContext.getBeanFactory().registerSingleton("liteflowConfig", config);
        applicationContext.refresh();
        new SpringAware().setApplicationContext(applicationContext);
        FlowBus.cleanCache();
        paymentService = mock(PaymentService.class);
        lineService = mock(ICreditLineService.class);
        when(paymentService.disburse(any(), any(), anyString())).thenReturn("DISBURSE-TEST");
        when(paymentService.deduct(any(), any(), anyString())).thenReturn("DEDUCT-TEST");
        FlowBus.addManagedNode("ocr", new OcrComponent());
        FlowBus.addManagedNode("kyc", new KycComponent());
        FlowBus.addManagedNode("buro", new BuroComponent());
        FlowBus.addManagedNode("lineCheck", new LineCheckComponent());
        FlowBus.addManagedNode("loanRate", new LoanRateComponent());
        FlowBus.addManagedNode("accountCheck", new AccountCheckComponent());
        FlowBus.addManagedNode("payment", new PaymentComponent(paymentService));
        FlowBus.addManagedNode("repayPlan", new RepayPlanComponent(new RepayPlanEngine()));
        FlowBus.addManagedNode("lineOccupy", new LineOccupyComponent(lineService));
        FlowBus.addManagedNode("channel", new RepayChannelComponent());
        FlowBus.addManagedNode("writeOff", new WriteOffComponent(new WriteOffEngine()));
        FlowBus.addManagedNode("lineRelease", new LineReleaseComponent(lineService));
        FlowBus.addManagedNode("settle", new SettleComponent());
        FlowBus.addManagedNode("overdue", new OverdueComponent());
        FlowBus.addManagedNode("collection", new CollectionComponent());
        flowExecutor = new FlowExecutor(config);
        flowExecutor.init(true);
    }

    @AfterAll
    static void stopEngine() {
        FlowBus.cleanCache();
    }

    @Test
    void executesCreditLoanDisburseRepayAndPostloanChains() {
        CreditApply creditApply = new CreditApply();
        creditApply.setApplyNo("CA1");
        creditApply.setBuroScore(680);
        CreditFlowContext credit = context("CREDIT");
        credit.setCreditApply(creditApply);
        credit.getVariables().put("documentCount", 2);
        assertSuccess(CreditFlowChainExecutor.CREDIT_CHAIN, credit);
        assertEquals(2, credit.getVariables().get("ocrSnapshotCount"));
        assertEquals(680, credit.getVariables().get("buroScore"));

        LoanApply loanApply = loanApply();
        CreditLine line = new CreditLine();
        line.setBizStatus("NORMAL");
        line.setAvailableAmount(new BigDecimal("1000"));
        CreditFlowContext loan = context("LOAN");
        loan.setLoanApply(loanApply);
        loan.setCreditLine(line);
        assertSuccess(CreditFlowChainExecutor.LOAN_CHAIN, loan);
        assertEquals(new BigDecimal("0.12"), loan.getVariables().get("interestRate"));

        CreditProduct product = new CreditProduct();
        product.setTaxRate(BigDecimal.ZERO);
        product.setFeeRate(BigDecimal.ZERO);
        LoanContract contract = new LoanContract();
        contract.setBillNo("LN1");
        contract.setPrincipal(new BigDecimal("100"));
        contract.setInterestRate(new BigDecimal("0.12"));
        contract.setRepayMethod("EQUAL_INSTALLMENT");
        contract.setLoanTerm(1);
        CreditFlowContext disburse = context("DISBURSE");
        disburse.setLoanApply(loanApply);
        disburse.setLoanContract(contract);
        disburse.setProduct(product);
        assertSuccess(CreditFlowChainExecutor.DISBURSE_CHAIN, disburse);
        org.junit.jupiter.api.Assertions.assertNull(contract.getDisburseTransNo());
        assertInstanceOf(RepayPlanResult.class, disburse.getResult());
        verify(lineService).occupy(any(), any(), any(), any(), any());

        RepayApply repayApply = new RepayApply();
        repayApply.setApplyNo("RA1");
        repayApply.setRepayAmount(new BigDecimal("100"));
        repayApply.setPayChannel("SPEI");
        CreditFlowContext deduct = context("REPAY_DEDUCT");
        deduct.setRepayApply(repayApply);
        assertSuccess(CreditFlowChainExecutor.REPAY_DEDUCT_CHAIN, deduct);
        org.junit.jupiter.api.Assertions.assertNull(repayApply.getPaymentTransNo());
        assertEquals("SPEI", deduct.getVariables().get("payChannel"));

        RepaySchedule schedule = schedule();
        CreditFlowContext repay = context("REPAY");
        repay.setRepayApply(repayApply);
        repay.setRepaySchedules(List.of(schedule));
        repay.setLoanContract(contract);
        assertSuccess(CreditFlowChainExecutor.REPAY_CHAIN, repay);
        assertEquals("PAID", schedule.getBizStatus());
        assertEquals(Boolean.TRUE, repay.getVariables().get("settled"));

        RepaySchedule overdueSchedule = schedule();
        overdueSchedule.setBizStatus("OVERDUE");
        CreditFlowContext overdue = context("POSTLOAN_OVERDUE");
        overdue.setRepaySchedule(overdueSchedule);
        overdue.getVariables().put("days", 3L);
        assertSuccess(CreditFlowChainExecutor.POSTLOAN_OVERDUE_CHAIN, overdue);
        assertEquals(3L, overdue.getVariables().get("overdueDays"));

        CreditFlowContext collection = context("POSTLOAN");
        collection.setResult(88L);
        assertSuccess(CreditFlowChainExecutor.POSTLOAN_COLLECTION_CHAIN, collection);
        assertEquals(88L, collection.getVariables().get("collectionRecordId"));
    }

    @Test
    void singleCreditModeRepaymentDoesNotReleaseCreditLine() {
        clearInvocations(lineService);
        RepayApply repayApply = new RepayApply();
        repayApply.setApplyNo("RA-SINGLE");
        repayApply.setRepayAmount(new BigDecimal("100"));
        CreditFlowContext repay = repayContext(repayApply, "SINGLE");

        assertSuccess(CreditFlowChainExecutor.REPAY_CHAIN, repay);

        assertEquals(Boolean.FALSE, repay.getVariables().get("lineReleased"));
        verify(lineService, never()).release(any(), any(), any(), any(), any());
    }

    @Test
    void cycleCreditModeRepaymentReleasesCreditLine() {
        clearInvocations(lineService);
        RepayApply repayApply = new RepayApply();
        repayApply.setApplyNo("RA-CYCLE");
        repayApply.setRepayAmount(new BigDecimal("100"));
        CreditFlowContext repay = repayContext(repayApply, "CYCLE");

        assertSuccess(CreditFlowChainExecutor.REPAY_CHAIN, repay);

        assertEquals(Boolean.TRUE, repay.getVariables().get("lineReleased"));
        verify(lineService).release(eq(3L), eq(new BigDecimal("100")), eq("还款释放"), eq("REPAY"), eq("RA-CYCLE"));
    }

    @Test
    void revolvingAliasCreditModeRepaymentReleasesCreditLine() {
        clearInvocations(lineService);
        RepayApply repayApply = new RepayApply();
        repayApply.setApplyNo("RA-REVOLVING");
        repayApply.setRepayAmount(new BigDecimal("100"));
        CreditFlowContext repay = repayContext(repayApply, "REVOLVING");

        assertSuccess(CreditFlowChainExecutor.REPAY_CHAIN, repay);

        assertEquals(Boolean.TRUE, repay.getVariables().get("lineReleased"));
        verify(lineService).release(eq(3L), eq(new BigDecimal("100")), eq("还款释放"), eq("REPAY"), eq("RA-REVOLVING"));
    }

    private CreditFlowContext repayContext(RepayApply repayApply, String creditMode) {
        LoanContract contract = new LoanContract();
        contract.setBillNo("LN-REPAY");
        contract.setLineId(3L);
        CreditProduct product = new CreditProduct();
        product.setCreditMode(creditMode);
        CreditFlowContext repay = context("REPAY");
        repay.setRepayApply(repayApply);
        repay.setRepaySchedules(List.of(schedule()));
        repay.setLoanContract(contract);
        repay.setProduct(product);
        return repay;
    }

    private CreditFlowContext context(String bizType) {
        CreditFlowContext context = new CreditFlowContext();
        context.setBizType(bizType);
        context.setBizId(1L);
        context.setBizNo("BIZ-1");
        return context;
    }

    private LoanApply loanApply() {
        LoanApply apply = new LoanApply();
        apply.setApplyNo("LA1");
        apply.setLineId(3L);
        apply.setLoanAmount(new BigDecimal("100"));
        apply.setInterestRate(new BigDecimal("0.12"));
        return apply;
    }

    private RepaySchedule schedule() {
        RepaySchedule schedule = new RepaySchedule();
        schedule.setScheduleId(9L);
        schedule.setPeriod(1);
        schedule.setFee(BigDecimal.ZERO);
        schedule.setOverdueFee(BigDecimal.ZERO);
        schedule.setInterest(BigDecimal.ZERO);
        schedule.setTax(BigDecimal.ZERO);
        schedule.setPrincipal(new BigDecimal("100"));
        schedule.setPaidFee(BigDecimal.ZERO);
        schedule.setPaidInterest(BigDecimal.ZERO);
        schedule.setPaidTax(BigDecimal.ZERO);
        schedule.setPaidPrincipal(BigDecimal.ZERO);
        schedule.setRemainAmount(new BigDecimal("100"));
        schedule.setBizStatus("DUE");
        return schedule;
    }

    private void assertSuccess(String chain, CreditFlowContext context) {
        LiteflowResponse response = flowExecutor.execute2Resp(chain, null, context);
        assertTrue(response.isSuccess(), () -> chain + " failed: " + response.getMessage());
    }
}
