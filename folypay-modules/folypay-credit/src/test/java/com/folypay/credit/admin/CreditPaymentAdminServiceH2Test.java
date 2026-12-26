package com.folypay.credit.admin;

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
import com.folypay.credit.admin.domain.CreditAdminCommand;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.mapper.CreditAdminCommandMapper;
import com.folypay.credit.admin.service.CreditAdminCommandExecutor;
import com.folypay.credit.admin.service.CreditPaymentAdminService;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 真实 MyBatis/H2 事务下的还款支付人工核对命令、幂等与账务隔离验收。 */
class CreditPaymentAdminServiceH2Test {

    private static final String JDBC_URL = "jdbc:h2:mem:credit_payment_admin;MODE=MySQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";

    private AnnotationConfigApplicationContext context;
    private CreditPaymentOrderMapper orderMapper;
    private CreditAdminCommandMapper commandMapper;
    private CreditPaymentAdminService service;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(MybatisConfig.class);
        DataSource dataSource = context.getBean(DataSource.class);
        createSchema(dataSource);
        jdbc = new JdbcTemplate(dataSource);
        orderMapper = context.getBean(CreditPaymentOrderMapper.class);
        commandMapper = context.getBean(CreditAdminCommandMapper.class);
        CreditAdminCommandExecutor executor = new CreditAdminCommandExecutor(commandMapper, new JsonMapper(),
            context.getBean(PlatformTransactionManager.class));
        service = new CreditPaymentAdminService(orderMapper, executor);
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void manualReviewResolvesIdempotentlyWithoutChangingAccountingFacts() throws Exception {
        seedOrder(1001L, "REPAYMENT", "SUCCESS", "Y", "FAILED",
            "POSTING_FAILED: 待核销还款计划不足", "NONE", 3);
        seedAccountingFacts();
        Map<String, Object> scheduleBefore = snapshot("repay_schedule", "schedule_id", 3001L);
        Map<String, Object> recordBefore = snapshot("repay_record", "record_id", 4001L);
        Map<String, Object> lineBefore = snapshot("credit_line", "line_id", 5001L);
        Map<String, Object> contractBefore = snapshot("loan_contract", "loan_contract_id", 6001L);
        Map<String, Object> applyBefore = snapshot("repay_apply", "repay_apply_id", 2001L);

        CreditCommandReceiptVo first = service.manualReview(1001L,
            command("MR-OK-1", "3", "已核对重复支付，等待退款处置"), "alice");

        assertFalse(first.isIdempotentReplay());
        Map<?, ?> result = assertInstanceOf(Map.class, first.getResult());
        assertEquals("PAYMENT_MANUAL_REVIEW", result.get("action"));
        assertEquals("RESOLVED", result.get("manualReviewStatus"));
        assertEquals("alice", result.get("manualReviewedBy"));
        assertEquals("已核对重复支付，等待退款处置", result.get("manualReviewReason"));
        assertEquals("SUCCESS", result.get("status"));
        assertEquals("Y", result.get("finalFlag"));
        assertEquals("FAILED", result.get("localPostingStatus"));
        assertEquals("POSTING_FAILED: 待核销还款计划不足", result.get("postingError"));

        CreditPaymentOrder stored = orderMapper.selectById(1001L);
        assertEquals("RESOLVED", stored.getManualReviewStatus());
        assertEquals("alice", stored.getManualReviewedBy());
        assertEquals("已核对重复支付，等待退款处置", stored.getManualReviewReason());
        assertEquals(4, stored.getVersion());
        assertEquals("SUCCESS", stored.getStatus());
        assertEquals("Y", stored.getFinalFlag());
        assertEquals("SUCCESS", stored.getChannelResult());
        assertEquals("FAILED", stored.getLocalPostingStatus());
        assertEquals("POSTING_FAILED: 待核销还款计划不足", stored.getPostingError());

        assertEquals(scheduleBefore, snapshot("repay_schedule", "schedule_id", 3001L));
        assertEquals(recordBefore, snapshot("repay_record", "record_id", 4001L));
        assertEquals(lineBefore, snapshot("credit_line", "line_id", 5001L));
        assertEquals(contractBefore, snapshot("loan_contract", "loan_contract_id", 6001L));
        assertEquals(applyBefore, snapshot("repay_apply", "repay_apply_id", 2001L));

        CreditCommandReceiptVo replay = service.manualReview(1001L,
            command("MR-OK-1", "3", "已核对重复支付，等待退款处置"), "alice");
        assertTrue(replay.isIdempotentReplay());
        Map<?, ?> replayResult = assertInstanceOf(Map.class, replay.getResult());
        for (String key : List.of("paymentOrderId", "action", "status", "localPostingStatus", "postingError",
            "manualReviewStatus", "manualReviewedBy", "manualReviewedTime", "manualReviewReason", "version")) {
            assertEquals(String.valueOf(result.get(key)), String.valueOf(replayResult.get(key)), key);
        }
        assertEquals(4, orderMapper.selectById(1001L).getVersion());
        assertEquals(1L, commandMapper.selectCount(null));

        CreditCommandReceiptVo anotherRequest = service.manualReview(1001L,
            command("MR-OK-2", "4", "第二次核对不覆盖首次审计"), "bob");
        Map<?, ?> anotherResult = assertInstanceOf(Map.class, anotherRequest.getResult());
        assertEquals("alice", anotherResult.get("manualReviewedBy"));
        assertEquals("已核对重复支付，等待退款处置", anotherResult.get("manualReviewReason"));
        assertEquals(4, orderMapper.selectById(1001L).getVersion());
        assertEquals(4, anotherResult.get("version"));
        assertEquals(2L, commandMapper.selectCount(null));
        assertEquals(scheduleBefore, snapshot("repay_schedule", "schedule_id", 3001L));
        assertEquals(recordBefore, snapshot("repay_record", "record_id", 4001L));
        assertEquals(lineBefore, snapshot("credit_line", "line_id", 5001L));
        assertEquals(contractBefore, snapshot("loan_contract", "loan_contract_id", 6001L));
        assertEquals(applyBefore, snapshot("repay_apply", "repay_apply_id", 2001L));
    }

    @Test
    void rejectsIllegalTypeStatusPostingOfferStaleVersionAndBlankReasonWithoutWrites() {
        seedOrder(1101L, "DOWN_PAYMENT", "SUCCESS", "Y", "FAILED", "待核销", "NONE", 1);
        seedOrder(1102L, "REPAYMENT", "PROCESSING", "N", "PENDING", null, "NONE", 1);
        seedOrder(1103L, "REPAYMENT", "SUCCESS", "Y", "NONE", null, "NONE", 1);
        seedOrder(1104L, "REPAYMENT", "SUCCESS", "Y", "POSTED", null, "NONE", 1);
        seedOrder(1105L, "REPAYMENT", "SUCCESS", "N", "FAILED", "待核销", "NONE", 1);
        seedOrder(1106L, "REPAYMENT", "SUCCESS", "Y", "FAILED", "待核销", "NONE", 2);

        assertRejected(1101L, command("MR-BAD-1", "1", "非还款支付"), "仅还款支付");
        assertRejected(1102L, command("MR-BAD-2", "1", "渠道未终态"), "仅渠道最终成功");
        assertRejected(1103L, command("MR-BAD-3", "1", "本地未开始入账"), "仅本地入账未完成");
        assertRejected(1104L, command("MR-BAD-4", "1", "已入账"), "已完成本地入账");
        assertRejected(1105L, command("MR-BAD-5", "1", "渠道失败"), "仅渠道最终成功");
        assertRejected(1106L, command("MR-BAD-6", "1", "过期版本"), "版本已变化");
        assertRejected(1106L, command("MR-BAD-7", "2", "   "), "原因不能为空");

        for (long id = 1101L; id <= 1106L; id++) {
            CreditPaymentOrder order = orderMapper.selectById(id);
            assertEquals("NONE", order.getManualReviewStatus(), "非法命令不得写支付单: " + id);
            assertEquals(id == 1106L ? 2 : 1, order.getVersion(), "非法命令不得修改版本: " + id);
        }
        assertEquals(0L, commandMapper.selectCount(null));
    }

    private void assertRejected(Long paymentOrderId, CreditAdminCommandBo command, String message) {
        ServiceException error = assertThrows(ServiceException.class,
            () -> service.manualReview(paymentOrderId, command, "alice"));
        assertTrue(error.getMessage().contains(message), error.getMessage());
    }

    private CreditAdminCommandBo command(String requestId, String expectedVersion, String reason) {
        CreditAdminCommandBo bo = new CreditAdminCommandBo();
        bo.setRequestId(requestId);
        bo.setExpectedVersion(expectedVersion);
        bo.setReason(reason);
        return bo;
    }

    private void seedOrder(Long orderId, String paymentType, String status, String finalFlag,
                           String localPostingStatus, String postingError, String manualReviewStatus,
                           int version) {
        jdbc.update("INSERT INTO credit_payment_order (payment_order_id, payment_no, payment_type, "
                + "business_request_no, business_no, amount, currency, channel, provider, merchant_id, "
                + "status, channel_result, final_flag, channel_trade_no, local_posting_status, posting_error, "
                + "manual_review_status, version, del_flag) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            orderId, "P" + orderId, paymentType, "REQ-" + orderId, "RA-" + orderId,
            new BigDecimal("100.00"), "MXN", "SPEI", "MOCK", "MOCK", status, status, finalFlag,
            "TRADE-" + orderId, localPostingStatus, postingError, manualReviewStatus, version, "0");
    }

    private void seedAccountingFacts() {
        jdbc.update("INSERT INTO repay_apply (repay_apply_id, apply_no, loan_contract_id, credit_contract_id, "
                + "customer_id, repay_type, repay_amount, currency, process_status, biz_status, del_flag) "
                + "VALUES (2001, 'RA-2001', 6001, 7001, 8001, 'NORMAL', 100.00, 'MXN', 'SUCCESS', 'TO_VERIFY', '0')");
        jdbc.update("INSERT INTO repay_schedule (schedule_id, loan_contract_id, credit_contract_id, period, "
                + "remain_amount, biz_status, del_flag) VALUES (3001, 6001, 7001, 1, 100.00, 'PAID', '0')");
        jdbc.update("INSERT INTO repay_record (record_id, repay_apply_id, loan_contract_id, credit_contract_id, "
                + "schedule_id, customer_id, amount, currency, biz_status, del_flag) "
                + "VALUES (4001, 2001, 6001, 7001, 3001, 8001, 100.00, 'MXN', 'SUCCESS', '0')");
        jdbc.update("INSERT INTO credit_line (line_id, credit_contract_id, customer_id, total_amount, "
                + "used_amount, available_amount, frozen_amount, currency, version, biz_status, del_flag) "
                + "VALUES (5001, 7001, 8001, 1000.00, 100.00, 900.00, 0.00, 'MXN', 1, 'NORMAL', '0')");
        jdbc.update("INSERT INTO loan_contract (loan_contract_id, bill_no, credit_contract_id, loan_apply_id, "
                + "line_id, customer_id, product_id, principal, currency, process_status, biz_status, del_flag) "
                + "VALUES (6001, 'BILL-6001', 7001, 9001, 5001, 8001, 9101, 1000.00, 'MXN', 'DISBURSED', 'REPAYING', '0')");
    }

    private Map<String, Object> snapshot(String table, String idColumn, Long id) {
        return jdbc.queryForMap("SELECT * FROM " + table + " WHERE " + idColumn + " = ?", id);
    }

    private static void createSchema(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP ALL OBJECTS");
        List.of(CreditPaymentOrder.class, CreditAdminCommand.class, RepayApply.class, RepaySchedule.class,
                RepayRecord.class, CreditLine.class, LoanContract.class)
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
        List<String> columns = fields.stream().map(CreditPaymentAdminServiceH2Test::column).toList();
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
    @MapperScan({"com.folypay.credit.mapper", "com.folypay.credit.admin.mapper"})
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
