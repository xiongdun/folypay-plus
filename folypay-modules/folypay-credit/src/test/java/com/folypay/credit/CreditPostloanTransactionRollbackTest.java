package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.IRepayScheduleService;
import com.folypay.credit.service.impl.RepayScheduleServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Outbox 写入失败时，同一 Spring 本地事务实际执行连接回滚。 */
@ExtendWith(MockitoExtension.class)
class CreditPostloanTransactionRollbackTest {

    @Mock
    private RepayScheduleMapper scheduleMapper;
    @Mock
    private LoanContractMapper loanContractMapper;
    @Mock
    private ICreditOutboxEventService outboxService;
    @Mock
    private CreditFlowChainExecutor flowChainExecutor;
    @Mock
    private IBizStatusLogService bizStatusLogService;
    @Mock
    private DataSource dataSource;
    @Mock
    private Connection connection;

    @Test
    void shouldRollbackConnectionWhenOverdueOutboxFails() throws Exception {
        RepaySchedule schedule = new RepaySchedule();
        schedule.setScheduleId(1L);
        schedule.setLoanContractId(2L);
        schedule.setPrincipal(new BigDecimal("1000"));
        schedule.setPaidPrincipal(BigDecimal.ZERO);
        schedule.setOverdueFee(BigDecimal.ZERO);
        schedule.setRemainAmount(new BigDecimal("1000"));
        schedule.setDueDate(LocalDateTime.now().minusDays(5));
        when(scheduleMapper.selectById(1L)).thenReturn(schedule);
        LoanContract contract = new LoanContract();
        contract.setCustomerId(11L);
        when(loanContractMapper.selectById(2L)).thenReturn(contract);
        doThrow(new ServiceException("模拟Outbox写入失败")).when(outboxService).enqueuePostloanEvent(any());
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.getAutoCommit()).thenReturn(true);
        RepayScheduleServiceImpl target = new RepayScheduleServiceImpl(scheduleMapper, loanContractMapper,
            outboxService, flowChainExecutor, bizStatusLogService);
        DataSourceTransactionManager transactionManager = new DataSourceTransactionManager(dataSource);
        TransactionInterceptor interceptor = new TransactionInterceptor(transactionManager,
            new AnnotationTransactionAttributeSource());
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.addAdvice(interceptor);
        IRepayScheduleService service = (IRepayScheduleService) proxyFactory.getProxy();

        assertThrows(ServiceException.class, () -> service.overdue(1L, new BigDecimal("0.36"), null));

        verify(connection).rollback();
        verify(connection, never()).commit();
        verify(outboxService).enqueuePostloanEvent(any());
    }
}
