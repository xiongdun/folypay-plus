package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.LoanApplyBo;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.impl.LoanApplyServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
 * 用信申请单元测试(审批/放款/额度联动)
 *
 * @author xiongdun
 * @since 2026/12/12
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
    @InjectMocks
    private LoanApplyServiceImpl applyService;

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
        apply.setLoanTerm(12);
        apply.setBizStatus(status);
        return apply;
    }

    @Test
    void testApprove() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(1L);
        applyService.approve(bo);
        assertEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), apply.getBizStatus());
    }

    @Test
    void testDisburse_OccupyLineAndGenerateContract() {
        LoanApply apply = buildApply(LoanBizStatusEnum.TO_DISBURSE.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(productMapper.selectById(any())).thenReturn(new CreditProduct());
        RepayPlanResult plan = new RepayPlanResult();
        List<RepaySchedule> schedules = new ArrayList<>();
        schedules.add(new RepaySchedule());
        plan.setSchedules(schedules);
        plan.setTotalInterest(BigDecimal.TEN);
        plan.setTotalTax(BigDecimal.ONE);
        plan.setTotalAmount(new BigDecimal("10011"));
        when(repayPlanEngine.generate(any(), any(), any())).thenReturn(plan);

        applyService.disburse(1L);

        verify(lineService).occupy(any(), any(), any(), any(), any());
        verify(loanContractMapper).insert(any(LoanContract.class));
        verify(scheduleMapper).insert(any(RepaySchedule.class));
        assertEquals(LoanBizStatusEnum.DISBURSED.getCode(), apply.getBizStatus());
    }

    @Test
    void testDisburse_WhenNotToDisburse() {
        LoanApply apply = buildApply(LoanBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        assertThrows(ServiceException.class, () -> applyService.disburse(1L));
    }

}
