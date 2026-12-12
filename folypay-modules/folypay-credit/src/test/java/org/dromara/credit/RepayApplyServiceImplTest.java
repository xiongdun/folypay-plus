package org.dromara.credit;

import org.dromara.common.core.exception.ServiceException;
import org.dromara.credit.core.WriteOffEngine;
import org.dromara.credit.core.WriteOffResult;
import org.dromara.credit.domain.LoanContract;
import org.dromara.credit.domain.RepayApply;
import org.dromara.credit.domain.RepayRecord;
import org.dromara.credit.domain.RepaySchedule;
import org.dromara.credit.enums.LoanContractStatusEnum;
import org.dromara.credit.enums.ProcessStatusEnum;
import org.dromara.credit.mapper.LoanContractMapper;
import org.dromara.credit.mapper.RepayApplyMapper;
import org.dromara.credit.mapper.RepayRecordMapper;
import org.dromara.credit.mapper.RepayScheduleMapper;
import org.dromara.credit.service.ICreditLineService;
import org.dromara.credit.service.impl.RepayApplyServiceImpl;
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
    @InjectMocks
    private RepayApplyServiceImpl applyService;

    @Test
    void testDeduct() {
        RepayApply apply = new RepayApply();
        apply.setRepayApplyId(1L);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        applyService.deduct(1L);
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
        when(scheduleMapper.selectCount(any())).thenReturn(0L);

        applyService.verify(1L);

        verify(recordMapper).insert(any(RepayRecord.class));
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
