package com.folypay.credit;

import com.folypay.credit.core.RepayPlanEngine;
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

    private CreditApplyServiceImpl creditApplyService;
    private CreditLineServiceImpl creditLineService;
    private LoanApplyServiceImpl loanApplyService;
    private RepayApplyServiceImpl repayApplyService;

    @BeforeEach
    void setup() {
        creditLineService = new CreditLineServiceImpl(lineMapper, lineLogMapper);
        creditApplyService = new CreditApplyServiceImpl(applyMapper, contractMapper, lineMapper, productMapper);
        loanApplyService = new LoanApplyServiceImpl(loanApplyMapper, loanContractMapper, scheduleMapper,
            productMapper, creditLineService, new RepayPlanEngine());
        repayApplyService = new RepayApplyServiceImpl(repayApplyMapper, scheduleMapper, recordMapper,
            loanContractMapper, creditLineService, new WriteOffEngine());
    }

    @Test
    void testFullLifecycle() {
        // 1. 授信审批: 生成授信合同 + 开立额度
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyAmount(new BigDecimal("12000"));
        apply.setCurrency("MXN");
        apply.setCustomerId(11L);
        apply.setProductId(22L);
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditProduct product = new CreditProduct();
        product.setInterestRate(new BigDecimal("0.12"));
        product.setCatRate(new BigDecimal("0.20"));
        product.setTaxRate(BigDecimal.ZERO);
        product.setFeeRate(BigDecimal.ZERO);
        when(productMapper.selectById(22L)).thenReturn(product);
        CreditApplyBo approveBo = new CreditApplyBo();
        approveBo.setApplyId(1L);
        approveBo.setApprover("admin");
        creditApplyService.approve(approveBo);
        assertEquals(GrantBizStatusEnum.EFFECTIVE.getCode(), apply.getBizStatus());
        verify(contractMapper).insert(any(CreditContract.class));
        verify(lineMapper).insert(any(CreditLine.class));

        // 2. 用信审批 + 放款: 占额度 + 生成借据与还款计划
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
        loanApply.setLoanTerm(12);
        loanApply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
        when(loanApplyMapper.selectById(2L)).thenReturn(loanApply);
        LoanApplyBo loanBo = new LoanApplyBo();
        loanBo.setLoanApplyId(2L);
        loanApplyService.approve(loanBo);
        assertEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), loanApply.getBizStatus());
        CreditLine line = new CreditLine();
        line.setLineId(3L);
        line.setTotalAmount(new BigDecimal("12000"));
        line.setUsedAmount(BigDecimal.ZERO);
        line.setAvailableAmount(new BigDecimal("12000"));
        line.setFrozenAmount(BigDecimal.ZERO);
        line.setBizStatus("NORMAL");
        line.setVersion(0);
        when(lineMapper.selectById(3L)).thenReturn(line);
        when(lineMapper.updateById(any(CreditLine.class))).thenReturn(1);
        loanApplyService.disburse(2L);
        assertEquals(LoanBizStatusEnum.DISBURSED.getCode(), loanApply.getBizStatus());
        verify(loanContractMapper).insert(any(LoanContract.class));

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
        when(repayApplyMapper.selectById(4L)).thenReturn(repayApply);
        List<RepaySchedule> schedules = new ArrayList<>();
        RepaySchedule schedule = new RepaySchedule();
        schedule.setFee(BigDecimal.ZERO);
        schedule.setOverdueFee(BigDecimal.ZERO);
        schedule.setInterest(BigDecimal.ZERO);
        schedule.setTax(BigDecimal.ZERO);
        schedule.setPrincipal(BigDecimal.ZERO);
        schedule.setPaidFee(BigDecimal.ZERO);
        schedule.setPaidInterest(BigDecimal.ZERO);
        schedule.setPaidTax(BigDecimal.ZERO);
        schedule.setPaidPrincipal(BigDecimal.ZERO);
        schedule.setRemainAmount(BigDecimal.ZERO);
        schedules.add(schedule);
        when(scheduleMapper.selectList(any())).thenReturn(schedules);
        LoanContract contract = new LoanContract();
        contract.setLoanContractId(5L);
        contract.setLineId(3L);
        when(loanContractMapper.selectById(5L)).thenReturn(contract);
        when(scheduleMapper.selectCount(any())).thenReturn(0L);
        repayApplyService.verify(4L);
        assertEquals("VERIFIED", repayApply.getBizStatus());
        assertEquals(LoanContractStatusEnum.SETTLED.getCode(), contract.getBizStatus());
        verify(recordMapper).insert(any(RepayRecord.class));
    }

}
