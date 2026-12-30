package com.folypay.credit;

import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.core.WriteOffEngine;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.bo.LoanApplyBo;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.enums.LoanContractStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineLogMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.impl.CreditApplyServiceImpl;
import com.folypay.credit.service.impl.CreditLineServiceImpl;
import com.folypay.credit.service.impl.LoanApplyServiceImpl;
import com.folypay.credit.service.impl.RepayApplyServiceImpl;
import com.folypay.credit.service.IApproveLogService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.service.impl.RepaymentPostingService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 信贷全生命周期联调测试
 * 真实 service 协作 + mock mapper, 验证 授信->用信->放款->还款->结清 业务闭环
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class CreditLifecycleTest {

    @Mock
    private CreditApplyMapper applyMapper;
    @Mock
    private CreditContractMapper contractMapper;
    @Mock
    private CreditLineMapper lineMapper;
    @Mock
    private CreditLineLogMapper lineLogMapper;
    @Mock
    private CreditProductMapper productMapper;
    @Mock
    private LoanApplyMapper loanApplyMapper;
    @Mock
    private LoanContractMapper loanContractMapper;
    @Mock
    private RepayScheduleMapper scheduleMapper;
    @Mock
    private RepayApplyMapper repayApplyMapper;
    @Mock
    private RepayRecordMapper recordMapper;
    @Mock
    private IApproveLogService approveLogService;
    @Mock
    private RiskService riskService;
    @Mock
    private RiskDecisionRequestFactory riskRequestFactory;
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

    private CreditApplyServiceImpl creditApplyService;
    private CreditLineServiceImpl creditLineService;
    private LoanApplyServiceImpl loanApplyService;
    private RepayApplyServiceImpl repayApplyService;

    @BeforeEach
    void setup() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
            LoanApply.class);
        creditLineService = new CreditLineServiceImpl(lineMapper, lineLogMapper, bizStatusLogService);
        creditApplyService = new CreditApplyServiceImpl(applyMapper, contractMapper, lineMapper, productMapper,
            approveLogService, new RiskSuggestionValidator(), mallNotifyService,
            org.mockito.Mockito.mock(com.folypay.credit.service.ILoanContractService.class),
            flowChainExecutor, bizStatusLogService);
        loanApplyService = new LoanApplyServiceImpl(loanApplyMapper, loanContractMapper, scheduleMapper,
            productMapper, creditLineService, new RepayPlanEngine(), riskService, riskRequestFactory,
            lineMapper, contractMapper, approveLogService, outboxEventService, mallNotifyService,
            flowChainExecutor, bizStatusLogService, paymentApplicationService);
        // 构造真实核销服务，验证手动核销与统一支付成功复用同一事务实现。
        RepaymentPostingService repaymentPostingService = new RepaymentPostingService(repayApplyMapper,
            scheduleMapper, recordMapper, loanContractMapper, productMapper, flowChainExecutor, bizStatusLogService,
            outboxEventService, mallNotifyService);
        repayApplyService = new RepayApplyServiceImpl(repayApplyMapper, bizStatusLogService,
            paymentApplicationService, repaymentPostingService);
        org.mockito.Mockito.lenient().when(loanApplyMapper.update(
            org.mockito.ArgumentMatchers.isNull(), any())).thenReturn(1);
        org.mockito.Mockito.lenient().when(lineMapper.updateById(any(CreditLine.class))).thenReturn(1);
        org.mockito.Mockito.lenient().when(flowChainExecutor.execute(
            org.mockito.ArgumentMatchers.anyString(), any(CreditFlowContext.class))).thenAnswer(invocation -> {
            String chain = invocation.getArgument(0);
            CreditFlowContext context = invocation.getArgument(1);
            if (CreditFlowChainExecutor.DISBURSE_CHAIN.equals(chain)) {
                creditLineService.occupy(context.getLoanApply().getLineId(), context.getLoanApply().getLoanAmount(),
                    "用信放款", "LOAN", context.getLoanApply().getApplyNo());
                context.setResult(new RepayPlanEngine().generate(context.getLoanContract(),
                    context.getProduct().getTaxRate(), context.getProduct().getFeeRate()));
            } else if (CreditFlowChainExecutor.REPAY_CHAIN.equals(chain)) {
                WriteOffResult result = new WriteOffEngine().writeOff(context.getRepaySchedules(),
                    context.getRepayApply().getRepayAmount());
                context.setResult(result);
                if (result.getPrincipal().compareTo(BigDecimal.ZERO) > 0) {
                    creditLineService.release(context.getLoanContract().getLineId(), result.getPrincipal(),
                        "还款释放", "REPAY", context.getRepayApply().getApplyNo());
                }
                context.getVariables().put("settled", context.getRepaySchedules().stream()
                    .allMatch(schedule -> "PAID".equals(schedule.getBizStatus())));
            } else if (CreditFlowChainExecutor.REPAY_DEDUCT_CHAIN.equals(chain)) {
                context.getRepayApply().setPaymentTransNo("PAY-TEST");
            }
            return context;
        });
    }

    @Test
    void testFullLifecycle() {
        // 1. 授信审批: 生成授信合同 + 开立额度
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyAmount(new BigDecimal("12000"));
        apply.setApplyTerm(12);
        apply.setCurrency("MXN");
        apply.setCustomerId(11L);
        apply.setProductId(22L);
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        apply.setRiskDecisionId(77L);
        apply.setRiskProcessStatus("SUCCESS");
        apply.setRiskResult("PASS");
        apply.setRiskFinalFlag("Y");
        apply.setRiskSuggestAmount(new BigDecimal("12000"));
        apply.setRiskSuggestRate(new BigDecimal("0.12"));
        apply.setRiskSuggestTerm(12);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditProduct product = new CreditProduct();
        product.setInterestRate(new BigDecimal("0.12"));
        product.setCatRate(new BigDecimal("0.20"));
        product.setTaxRate(BigDecimal.ZERO);
        product.setFeeRate(BigDecimal.ZERO);
        product.setBizStatus("ON_SHELF");
        product.setCurrency("MXN");
        product.setMinAmount(new BigDecimal("1000"));
        product.setMaxAmount(new BigDecimal("20000"));
        product.setMinTerm(1);
        product.setMaxTerm(24);
        when(productMapper.selectById(22L)).thenReturn(product);
        CreditApplyBo approveBo = new CreditApplyBo();
        approveBo.setApplyId(1L);
        approveBo.setApprover("admin");
        creditApplyService.approve(approveBo);
        assertEquals(GrantBizStatusEnum.EFFECTIVE.getCode(), apply.getBizStatus());
        verify(contractMapper).insert(any(CreditContract.class));
        verify(lineMapper).insert(any(CreditLine.class));

        // 2. 用信审批 + 放款: 风险通过仅进入待放款，独立校验后占额度并生成借据
        LoanApply loanApply = new LoanApply();
        loanApply.setLoanApplyId(2L);
        loanApply.setApplyNo("LA001");
        loanApply.setLineId(3L);
        loanApply.setLoanAmount(new BigDecimal("12000"));
        loanApply.setCurrency("MXN");
        loanApply.setCustomerId(11L);
        loanApply.setProductId(22L);
        loanApply.setCreditContractId(33L);
        loanApply.setRepayMethod("EQUAL_INSTALLMENT");
        loanApply.setInterestRate(new BigDecimal("0.12"));
        loanApply.setLoanTerm(12);
        loanApply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
        when(loanApplyMapper.selectById(2L)).thenReturn(loanApply);
        CreditLine line = new CreditLine();
        line.setLineId(3L);
        line.setCreditContractId(33L);
        line.setCustomerId(11L);
        line.setProductId(22L);
        line.setCurrency("MXN");
        line.setTotalAmount(new BigDecimal("12000"));
        line.setUsedAmount(BigDecimal.ZERO);
        line.setAvailableAmount(new BigDecimal("12000"));
        line.setFrozenAmount(BigDecimal.ZERO);
        line.setBizStatus("NORMAL");
        line.setVersion(0);
        when(lineMapper.selectById(3L)).thenReturn(line);
        CreditContract creditContract = new CreditContract();
        creditContract.setContractId(33L);
        creditContract.setCustomerId(11L);
        creditContract.setProductId(22L);
        creditContract.setCurrency("MXN");
        creditContract.setBizStatus("EFFECTIVE");
        when(contractMapper.selectById(33L)).thenReturn(creditContract);
        RiskResult riskPass = RiskResult.pass(670);
        riskPass.setDecisionId(88L);
        riskPass.setRequestId("LA001");
        when(riskRequestFactory.loanSnapshot(any())).thenReturn(new RemoteRiskDecisionBo());
        when(riskService.evaluate(any())).thenReturn(riskPass);
        LoanApplyBo loanBo = new LoanApplyBo();
        loanBo.setLoanApplyId(2L);
        loanApplyService.approve(loanBo);
        assertEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), loanApply.getBizStatus());
        when(paymentApplicationService.getByBusinessRequest("DISBURSEMENT", "LA001")).thenReturn(null);
        CreditPaymentOrderVo payment = new CreditPaymentOrderVo();
        payment.setPaymentOrderId(99L);
        payment.setStatus("PROCESSING");
        payment.setLocalPostingStatus("NONE");
        when(paymentApplicationService.create(any())).thenReturn(payment);
        loanApplyService.disburse(2L);
        verify(paymentApplicationService).create(any());
        assertEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), loanApply.getBizStatus());
        verify(loanContractMapper, org.mockito.Mockito.never()).insert(any(LoanContract.class));

        // 3. 还款核销: 生成流水 + 恢复额度 + 借据结清
        RepayApply repayApply = new RepayApply();
        repayApply.setRepayApplyId(4L);
        repayApply.setApplyNo("RA001");
        repayApply.setLoanContractId(5L);
        repayApply.setCreditContractId(33L);
        repayApply.setCustomerId(11L);
        repayApply.setRepayAmount(new BigDecimal("12000"));
        repayApply.setCurrency("MXN");
        repayApply.setProcessStatus("SUCCESS");
        repayApply.setBizStatus("TO_VERIFY");
        when(repayApplyMapper.selectByIdForUpdate(4L)).thenReturn(repayApply);
        List<RepaySchedule> schedules = new ArrayList<>();
        RepaySchedule schedule = new RepaySchedule();
        schedule.setPeriod(1);
        schedule.setFee(BigDecimal.ZERO);
        schedule.setOverdueFee(BigDecimal.ZERO);
        schedule.setInterest(BigDecimal.ZERO);
        schedule.setTax(BigDecimal.ZERO);
        schedule.setPrincipal(new BigDecimal("12000"));
        schedule.setPaidFee(BigDecimal.ZERO);
        schedule.setPaidInterest(BigDecimal.ZERO);
        schedule.setPaidTax(BigDecimal.ZERO);
        schedule.setPaidPrincipal(BigDecimal.ZERO);
        schedule.setRemainAmount(new BigDecimal("12000"));
        schedule.setBizStatus("NOT_DUE");
        schedules.add(schedule);
        when(scheduleMapper.selectList(any())).thenReturn(schedules);
        LoanContract contract = new LoanContract();
        contract.setLoanContractId(5L);
        contract.setLineId(3L);
        when(loanContractMapper.selectById(5L)).thenReturn(contract);
        repayApplyService.verify(4L);
        assertEquals("VERIFIED", repayApply.getBizStatus());
        assertEquals(LoanContractStatusEnum.SETTLED.getCode(), contract.getBizStatus());
        verify(recordMapper).insert(any(RepayRecord.class));
    }

}
