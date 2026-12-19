package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.WriteOffEngine;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.enums.LoanContractStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.RepayApplyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 还款申请单元测试(扣款核销分离/核销/恢复额度/结清)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class RepayApplyServiceImplTest {

    @Mock
    private RepayApplyMapper applyMapper;
    @Mock
    private RepayScheduleMapper scheduleMapper;
    @Mock
    private RepayRecordMapper recordMapper;
    @Mock
    private LoanContractMapper loanContractMapper;
    @Mock
    private ICreditLineService lineService;
    @Mock
    private WriteOffEngine writeOffEngine;
    @Mock
    private ICreditOutboxEventService outboxEventService;
    @Mock
    private CreditFlowChainExecutor flowChainExecutor;
    @Mock
    private IBizStatusLogService bizStatusLogService;
    @InjectMocks
    private RepayApplyServiceImpl applyService;

    @BeforeEach
    void setupFlow() {
        org.mockito.Mockito.lenient().when(flowChainExecutor.execute(anyString(), any(CreditFlowContext.class))).thenAnswer(invocation -> {
            String chain = invocation.getArgument(0);
            CreditFlowContext context = invocation.getArgument(1);
            if (CreditFlowChainExecutor.REPAY_DEDUCT_CHAIN.equals(chain)) {
                context.getRepayApply().setPaymentTransNo("PAY-TEST");
            } else if (CreditFlowChainExecutor.REPAY_CHAIN.equals(chain)) {
                WriteOffResult result = writeOffEngine.writeOff(context.getRepaySchedules(),
                    context.getRepayApply().getRepayAmount());
                context.setResult(result);
                if (result.getPrincipal().compareTo(BigDecimal.ZERO) > 0) {
                    lineService.release(context.getLoanContract().getLineId(), result.getPrincipal(),
                        "还款释放", "REPAY", context.getRepayApply().getApplyNo());
                }
                context.getRepaySchedules().forEach(schedule -> schedule.setBizStatus("PAID"));
                context.getVariables().put("settled", true);
            }
            return context;
        });
    }

    @Test
    void testDeduct() {
        RepayApply apply = new RepayApply();
        apply.setRepayApplyId(1L);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        applyService.deduct(1L);
        verify(flowChainExecutor).execute(eq(CreditFlowChainExecutor.REPAY_DEDUCT_CHAIN), any(CreditFlowContext.class));
        assertEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus());
        assertEquals("TO_VERIFY", apply.getBizStatus());
    }

    @Test
    void testVerify() {
        RepayApply apply = new RepayApply();
        apply.setRepayApplyId(1L);
        apply.setApplyNo("RA001");
        apply.setLoanContractId(2L);
        apply.setCreditContractId(3L);
        apply.setCustomerId(11L);
        apply.setRepayAmount(new BigDecimal("1000"));
        apply.setCurrency("MXN");
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus("TO_VERIFY");
        when(applyMapper.selectById(1L)).thenReturn(apply);
        List<RepaySchedule> schedules = new ArrayList<>();
        schedules.add(new RepaySchedule());
        when(scheduleMapper.selectList(any())).thenReturn(schedules);
        WriteOffResult result = new WriteOffResult();
        result.setPrincipal(new BigDecimal("800"));
        result.setInterest(new BigDecimal("200"));
        when(writeOffEngine.writeOff(any(), any())).thenReturn(result);
        LoanContract contract = new LoanContract();
        contract.setLoanContractId(2L);
        contract.setLineId(5L);
        when(loanContractMapper.selectById(2L)).thenReturn(contract);

        applyService.verify(1L);

        verify(recordMapper).insert(any(RepayRecord.class));
        verify(flowChainExecutor).execute(eq(CreditFlowChainExecutor.REPAY_CHAIN), any(CreditFlowContext.class));
        verify(lineService).release(any(), any(), any(), any(), any());
        assertEquals("VERIFIED", apply.getBizStatus());
        assertEquals(LoanContractStatusEnum.SETTLED.getCode(), contract.getBizStatus());
    }

    @Test
    void testVerify_WhenNotDeducted() {
        RepayApply apply = new RepayApply();
        apply.setRepayApplyId(1L);
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus("TO_VERIFY");
        when(applyMapper.selectById(1L)).thenReturn(apply);
        assertThrows(ServiceException.class, () -> applyService.verify(1L));
    }

}
