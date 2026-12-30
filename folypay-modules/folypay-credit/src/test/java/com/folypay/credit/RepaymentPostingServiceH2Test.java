package com.folypay.credit;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.WriteOffEngine;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.RepaymentPostingService;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 真实MyBatis与H2事务下的还款核销可见性、期次边界和幂等验收。 */
class RepaymentPostingServiceH2Test {

    private static final String JDBC_URL = "jdbc:h2:mem:credit_repay_posting;MODE=MySQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";

    private AnnotationConfigApplicationContext context;
    private RepayApplyMapper applyMapper;
    private RepayScheduleMapper scheduleMapper;
    private RepayRecordMapper recordMapper;
    private LoanContractMapper contractMapper;
    private CreditPaymentOrderMapper orderMapper;
    private CreditFlowChainExecutor flowExecutor;
    private ICreditOutboxEventService outboxEventService;
    private MallNotifyService mallNotifyService;
    private RepaymentPostingService service;
    private JdbcTemplate jdbc;
    private TransactionTemplate transactions;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(MybatisConfig.class);
        DataSource dataSource = context.getBean(DataSource.class);
        createSchema(dataSource);
        jdbc = new JdbcTemplate(dataSource);
        applyMapper = context.getBean(RepayApplyMapper.class);
        scheduleMapper = context.getBean(RepayScheduleMapper.class);
        recordMapper = context.getBean(RepayRecordMapper.class);
        contractMapper = context.getBean(LoanContractMapper.class);
        orderMapper = context.getBean(CreditPaymentOrderMapper.class);
        flowExecutor = mock(CreditFlowChainExecutor.class);
        WriteOffEngine writeOffEngine = new WriteOffEngine();
        when(flowExecutor.execute(eq(CreditFlowChainExecutor.REPAY_CHAIN), any(CreditFlowContext.class)))
            .thenAnswer(invocation -> {
                CreditFlowContext flow = invocation.getArgument(1);
                WriteOffResult result = writeOffEngine.writeOff(flow.getRepaySchedules(),
                    flow.getRepayApply().getRepayAmount());
                flow.setResult(result);
                boolean settled = flow.getRepaySchedules() != null && !flow.getRepaySchedules().isEmpty()
                    && flow.getRepaySchedules().stream().allMatch(item -> "PAID".equals(item.getBizStatus()));
                flow.getVariables().put("settled", settled);
                return flow;
            });
        IBizStatusLogService bizStatusLogService = mock(IBizStatusLogService.class);
        outboxEventService = mock(ICreditOutboxEventService.class);
        mallNotifyService = mock(MallNotifyService.class);
        CreditProductMapper productMapper = context.getBean(CreditProductMapper.class);
        service = new RepaymentPostingService(applyMapper, scheduleMapper, recordMapper, contractMapper,
            productMapper, flowExecutor, bizStatusLogService, outboxEventService, mallNotifyService);
        transactions = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void verifyAfterSeparateDeductedCommitCompletesWriteOffAndIsIdempotent() {
        seedContract();
        seedSchedule(101L, 1, "100.00");
        seedSchedule(102L, 2, "200.00");
        seedApply(1L, "RA1", 1, "100.00", "PENDING", "TO_VERIFY", null);
        seedPaymentOrder(1L);
        CreditPaymentOrder order = paymentOrder(1L, "RA1", 1, "100.00");

        TransactionTemplate repeatableRead = transactionTemplate(TransactionDefinition.PROPAGATION_REQUIRED,
            TransactionDefinition.ISOLATION_REPEATABLE_READ);
        repeatableRead.executeWithoutResult(status -> {
            orderMapper.selectById(1L);
            transactionTemplate(TransactionDefinition.PROPAGATION_REQUIRES_NEW,
                TransactionDefinition.ISOLATION_REPEATABLE_READ)
                .executeWithoutResult(inner -> service.markDeducted(order));
            service.verify(1L, order);
        });

        RepayApply verified = applyMapper.selectById(1L);
        assertEquals("SUCCESS", verified.getProcessStatus());
        assertEquals("VERIFIED", verified.getBizStatus());
        RepaySchedule schedule = scheduleMapper.selectById(101L);
        assertEquals("PAID", schedule.getBizStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(schedule.getRemainAmount()));
        assertEquals(1L, recordMapper.selectCount(null));
        verify(outboxEventService, times(1)).enqueuePostloanEvent(any());

        transactions.executeWithoutResult(status -> service.verify(1L, order));

        assertEquals(1L, recordMapper.selectCount(null));
        verify(outboxEventService, times(1)).enqueuePostloanEvent(any());
    }

    @Test
    void earlySettlementWritesOffAllUnpaidSchedules() {
        seedContract();
        seedSchedule(101L, 1, "100.00");
        seedSchedule(102L, 2, "200.00");
        seedApply(4L, "RA4", null, "300.00", "SUCCESS", "TO_VERIFY", "SIM-MOCK-P4", "EARLY_SETTLEMENT");

        transactions.executeWithoutResult(status -> service.verify(4L, null));

        assertEquals("PAID", scheduleMapper.selectById(101L).getBizStatus());
        assertEquals("PAID", scheduleMapper.selectById(102L).getBizStatus());
        assertEquals("VERIFIED", applyMapper.selectById(4L).getBizStatus());
        assertEquals(1L, recordMapper.selectCount(null));
        verify(outboxEventService, times(2)).enqueuePostloanEvent(any());
        verify(mallNotifyService).notifyLoanSettled(any(), any());
    }

    @Test
    void specifiedPeriodOnlyWritesOffSelectedSchedule() {
        seedContract();
        seedSchedule(101L, 1, "100.00");
        seedSchedule(102L, 2, "200.00");
        seedApply(2L, "RA2", 2, "200.00", "SUCCESS", "TO_VERIFY", "SIM-MOCK-P2");

        transactions.executeWithoutResult(status -> service.verify(2L, null));

        RepaySchedule first = scheduleMapper.selectById(101L);
        assertEquals("NOT_DUE", first.getBizStatus());
        assertEquals(0, new BigDecimal("100.00").compareTo(first.getRemainAmount()));
        RepaySchedule second = scheduleMapper.selectById(102L);
        assertEquals("PAID", second.getBizStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(second.getRemainAmount()));
        assertEquals(1L, recordMapper.selectCount(null));
        assertEquals("REPAYING", contractMapper.selectById(21L).getBizStatus());
        verify(mallNotifyService, times(0)).notifyLoanSettled(any(), any());
    }

    @Test
    void specifiedPeriodInsufficientRemainRollsBackWholeVerification() {
        seedContract();
        seedSchedule(101L, 1, "100.00");
        seedSchedule(102L, 2, "200.00");
        seedApply(3L, "RA3", 2, "250.00", "SUCCESS", "TO_VERIFY", "SIM-MOCK-P3");

        assertThrows(ServiceException.class,
            () -> transactions.executeWithoutResult(status -> service.verify(3L, null)));

        RepaySchedule first = scheduleMapper.selectById(101L);
        assertEquals("NOT_DUE", first.getBizStatus());
        assertEquals(0, new BigDecimal("100.00").compareTo(first.getRemainAmount()));
        RepaySchedule second = scheduleMapper.selectById(102L);
        assertEquals("NOT_DUE", second.getBizStatus());
        assertEquals(0, new BigDecimal("200.00").compareTo(second.getRemainAmount()));
        RepayApply apply = applyMapper.selectById(3L);
        assertEquals("SUCCESS", apply.getProcessStatus());
        assertEquals("TO_VERIFY", apply.getBizStatus());
        assertEquals(0L, recordMapper.selectCount(null));
    }

    @Test
    void verifyLoadsContractProductIntoRepayFlowContext() {
        seedContract();
        jdbc.update("INSERT INTO credit_product (product_id, product_name, credit_mode, del_flag) VALUES (?, ?, ?, ?)",
            41L, "消费分期标准产品", "SINGLE", "0");
        seedSchedule(101L, 1, "100.00");
        seedApply(1L, "RA1", 1, "100.00", "SUCCESS", "TO_VERIFY", null);

        transactions.executeWithoutResult(status -> service.verify(1L, null));

        ArgumentCaptor<CreditFlowContext> captor = ArgumentCaptor.forClass(CreditFlowContext.class);
        verify(flowExecutor).execute(eq(CreditFlowChainExecutor.REPAY_CHAIN), captor.capture());
        assertEquals(41L, captor.getValue().getProduct().getProductId());
        assertEquals("SINGLE", captor.getValue().getProduct().getCreditMode());
    }

    private TransactionTemplate transactionTemplate(int propagation, int isolation) {
        TransactionTemplate template = new TransactionTemplate(
            context.getBean(PlatformTransactionManager.class));
        template.setPropagationBehavior(propagation);
        template.setIsolationLevel(isolation);
        return template;
    }

    private void seedContract() {
        jdbc.update("INSERT INTO loan_contract (loan_contract_id, bill_no, credit_contract_id, loan_apply_id, "
                + "line_id, customer_id, product_id, principal, currency, process_status, biz_status, del_flag) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            21L, "LN1", 33L, 11L, 31L, 100L, 41L, new BigDecimal("1000.00"), "MXN",
            "DISBURSED", "REPAYING", "0");
    }

    private void seedPaymentOrder(Long orderId) {
        jdbc.update("INSERT INTO credit_payment_order (payment_order_id, payment_no, del_flag) VALUES (?, ?, ?)",
            orderId, "P" + orderId, "0");
    }

    private void seedSchedule(Long scheduleId, int period, String remain) {
        BigDecimal amount = new BigDecimal(remain);
        jdbc.update("INSERT INTO repay_schedule (schedule_id, loan_contract_id, credit_contract_id, period, "
                + "principal, interest, fee, tax, overdue_fee, paid_principal, paid_interest, paid_fee, paid_tax, "
                + "remain_amount, biz_status, del_flag) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            scheduleId, 21L, 33L, period, amount, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
            BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, amount,
            "NOT_DUE", "0");
    }

    private void seedApply(Long applyId, String applyNo, Integer periodNo, String amount,
                           String processStatus, String bizStatus, String transNo) {
        seedApply(applyId, applyNo, periodNo, amount, processStatus, bizStatus, transNo, "PARTIAL");
    }

    private void seedApply(Long applyId, String applyNo, Integer periodNo, String amount,
                           String processStatus, String bizStatus, String transNo, String repayType) {
        jdbc.update("INSERT INTO repay_apply (repay_apply_id, apply_no, loan_contract_id, credit_contract_id, "
                + "customer_id, repay_type, repay_amount, currency, pay_channel, payment_trans_no, period_no, "
                + "process_status, biz_status, del_flag) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            applyId, applyNo, 21L, 33L, 100L, repayType, new BigDecimal(amount), "MXN", "SPEI",
            transNo, periodNo, processStatus, bizStatus, "0");
    }

    private CreditPaymentOrder paymentOrder(Long orderId, String applyNo, Integer periodNo, String amount) {
        CreditPaymentOrder order = new CreditPaymentOrder();
        order.setPaymentOrderId(orderId);
        order.setPaymentNo("P" + orderId);
        order.setPaymentType("REPAYMENT");
        order.setBusinessNo(applyNo);
        order.setRepayApplyId(1L);
        order.setLoanContractId(21L);
        order.setCustomerId(100L);
        order.setAmount(new BigDecimal(amount));
        order.setCurrency("MXN");
        order.setChannel("SPEI");
        order.setChannelTradeNo("SIM-MOCK-P" + orderId);
        order.setReferenceNo("SIMREF-P" + orderId);
        order.setPeriodNo(periodNo);
        return order;
    }

    private static void createSchema(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP ALL OBJECTS");
        List.of(LoanContract.class, RepayApply.class, RepaySchedule.class, RepayRecord.class,
                CreditPaymentOrder.class, CreditProduct.class)
            .forEach(type -> createTable(jdbc, type));
    }

    private static void createTable(JdbcTemplate jdbc, Class<?> entityType) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> type = entityType; type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                    continue;
                }
                TableField tableField = field.getAnnotation(TableField.class);
                if (tableField != null && !tableField.exist()) {
                    continue;
                }
                fields.add(field);
            }
        }
        List<String> columns = fields.stream().map(RepaymentPostingServiceH2Test::column).toList();
        jdbc.execute("CREATE TABLE " + entityType.getAnnotation(TableName.class).value()
            + " (" + String.join(", ", columns) + ")");
    }

    private static String column(Field field) {
        TableId id = field.getAnnotation(TableId.class);
        TableField tableField = field.getAnnotation(TableField.class);
        String name = id != null && !id.value().isBlank() ? id.value()
            : tableField != null && !tableField.value().isBlank() ? tableField.value() : underscore(field.getName());
        StringBuilder definition = new StringBuilder(name).append(' ').append(sqlType(field.getType(), field.getName()));
        if (id != null) {
            definition.append(" PRIMARY KEY");
        }
        if ("delFlag".equals(field.getName())) {
            definition.append(" DEFAULT '0'");
        }
        return definition.toString();
    }

    private static String sqlType(Class<?> type, String fieldName) {
        if (type == Long.class || type == long.class) {
            return "BIGINT";
        }
        if (type == Integer.class || type == int.class) {
            return "INT";
        }
        if (type == Boolean.class || type == boolean.class) {
            return "BOOLEAN";
        }
        if (type == BigDecimal.class) {
            return "DECIMAL(38,10)";
        }
        if (type == LocalDateTime.class || type == LocalDate.class) {
            return "TIMESTAMP";
        }
        if (type == String.class) {
            return "delFlag".equals(fieldName) ? "CHAR(1)" : "VARCHAR(10000)";
        }
        throw new IllegalArgumentException("Unsupported H2 field: " + type);
    }

    private static String underscore(String value) {
        return value.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
    }

    @Configuration(proxyBeanMethods = false)
    @MapperScan("com.folypay.credit.mapper")
    static class MybatisConfig {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(JDBC_URL, "sa", "");
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig().setDbConfig(new GlobalConfig.DbConfig())
                .setSqlInjector(new DefaultSqlInjector()));
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(dataSource);
            factory.setConfiguration(configuration);
            MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
            interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
            factory.setPlugins(interceptor);
            return factory.getObject();
        }

        @Bean
        PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }
    }
}
