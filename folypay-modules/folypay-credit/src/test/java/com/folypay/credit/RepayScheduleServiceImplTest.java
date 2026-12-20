package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.enums.RepayScheduleStatusEnum;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.RepayScheduleServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 还款计划单元测试(逾期判定与罚息计算)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class RepayScheduleServiceImplTest {

    @Mock
    private RepayScheduleMapper scheduleMapper;
    @Mock
    private LoanContractMapper loanContractMapper;
    @Mock
    private ICreditOutboxEventService outboxEventService;
    @Mock
    private CreditFlowChainExecutor flowChainExecutor;
    @Mock
    private IBizStatusLogService bizStatusLogService;

    @InjectMocks
    private RepayScheduleServiceImpl scheduleService;

    @Test
    void testOverdue() {
        RepaySchedule s = new RepaySchedule();
        s.setScheduleId(1L);
        s.setPrincipal(new BigDecimal("1000"));
        s.setPaidPrincipal(BigDecimal.ZERO);
        s.setOverdueFee(BigDecimal.ZERO);
        s.setRemainAmount(new BigDecimal("1000"));
        s.setDueDate(LocalDateTime.now().minusDays(10));
        s.setBizStatus(RepayScheduleStatusEnum.DUE.getCode());
        when(scheduleMapper.selectById(1L)).thenReturn(s);
        scheduleService.overdue(1L, new BigDecimal("0.36"), null);
        long days = ChronoUnit.DAYS.between(s.getDueDate(), LocalDateTime.now());
        BigDecimal expected = new BigDecimal("1000").multiply(new BigDecimal("0.36"))
            .multiply(BigDecimal.valueOf(days)).divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_UP);
        assertEquals(0, s.getOverdueFee().compareTo(expected));
        assertEquals(RepayScheduleStatusEnum.OVERDUE.getCode(), s.getBizStatus());
        verify(flowChainExecutor).execute(eq(CreditFlowChainExecutor.POSTLOAN_OVERDUE_CHAIN), any(CreditFlowContext.class));
        verify(bizStatusLogService).recordTransition(eq("POSTLOAN_SCHEDULE"), eq(1L), eq("1"),
            isNull(), isNull(), eq("DUE"), eq("OVERDUE"), eq("POSTLOAN_OVERDUE"), eq("snail-job"), isNull(), isNull());
    }

    @Test
    void testOverdueUsesRemainingPrincipal() {
        RepaySchedule s = new RepaySchedule();
        s.setScheduleId(2L);
        s.setPrincipal(new BigDecimal("1000"));
        s.setPaidPrincipal(new BigDecimal("400"));
        s.setOverdueFee(BigDecimal.ZERO);
        s.setRemainAmount(new BigDecimal("600"));
        s.setDueDate(LocalDateTime.now().minusDays(10));
        s.setBizStatus(RepayScheduleStatusEnum.DUE.getCode());
        when(scheduleMapper.selectById(2L)).thenReturn(s);

        scheduleService.overdue(2L, new BigDecimal("0.36"), null);

        long days = ChronoUnit.DAYS.between(s.getDueDate(), LocalDateTime.now());
        BigDecimal expected = new BigDecimal("600").multiply(new BigDecimal("0.36"))
            .multiply(BigDecimal.valueOf(days)).divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_UP);
        assertEquals(0, s.getOverdueFee().compareTo(expected));
    }

    @Test
    void testOverdue_WhenNotDue() {
        RepaySchedule s = new RepaySchedule();
        s.setScheduleId(1L);
        s.setDueDate(LocalDateTime.now().plusDays(10));
        when(scheduleMapper.selectById(1L)).thenReturn(s);
        assertThrows(ServiceException.class, () -> scheduleService.overdue(1L, new BigDecimal("0.36"), null));
    }

}
