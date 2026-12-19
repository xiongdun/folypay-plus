package com.folypay.mall.service.impl;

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
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallInstallmentDraft;
import com.folypay.mall.domain.MallInstallmentSubmission;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppInstallmentDraftSaveBo;
import com.folypay.mall.domain.vo.AppInstallmentDraftVo;
import com.folypay.mall.mapper.MallInstallmentDraftMapper;
import com.folypay.mall.mapper.MallInstallmentSubmissionMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

/** 真实MyBatis Mapper与H2验证草稿约束、版本、归属和只读门禁。 */
class AppInstallmentDraftH2IntegrationTest {

    private static final String JDBC_URL = "jdbc:h2:mem:mall_installment_draft;MODE=MySQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    private AnnotationConfigApplicationContext context;
    private AppInstallmentDraftServiceImpl draftService;
    private MallInstallmentDraftMapper draftMapper;
    private MallInstallmentSubmissionMapper submissionMapper;
    private MallCreditService mallCreditService;

    @BeforeEach
    void setUp() {
        DataSource dataSource = new DriverManagerDataSource(JDBC_URL, "sa", "");
        resetSchema(dataSource);
        context = new AnnotationConfigApplicationContext(TestConfig.class);
        draftService = Mockito.spy(context.getBean(AppInstallmentDraftServiceImpl.class));
        draftMapper = context.getBean(MallInstallmentDraftMapper.class);
        submissionMapper = context.getBean(MallInstallmentSubmissionMapper.class);
        mallCreditService = context.getBean(MallCreditService.class);
        doReturn(7L).when(draftService).currentUserId();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        seedOrder(jdbc, 1L, "MO1", 7L);
        seedOrder(jdbc, 2L, "MO2", 7L);
        seedOrder(jdbc, 3L, "OTHER", 8L);
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void saveRestoreAndRejectStaleOrEmptyOverwrite() {
        AppInstallmentDraftVo first = draftService.save("MO1", "PERSONAL",
            bo(0, "{\"mobile\":\"+525512345678\"}"));
        assertEquals(1, first.getVersion());
        assertFalse(first.getReadOnly());

        AppInstallmentDraftVo second = draftService.save("MO1", "PERSONAL",
            bo(1, "{\"mobile\":\"+525512345679\",\"curp\":\"XAXX010101HDFXXX01\"}"));
        assertEquals(2, second.getVersion());
        assertEquals(second.getContent(), draftService.get("MO1", "PERSONAL").getContent());

        assertThrows(ServiceException.class, () -> draftService.save("MO1", "PERSONAL",
            bo(1, "{\"mobile\":\"+525500000000\"}")));
        assertThrows(ServiceException.class, () -> draftService.save("MO1", "PERSONAL",
            bo(2, "{\"mobile\":\"  \",\"curp\":null}")));
        assertThrows(ServiceException.class, () -> draftService.save("MO1", "PERSONAL",
            bo(2, "not-json")));
        assertEquals(second.getContent(), draftService.get("MO1", "PERSONAL").getContent());
    }

    @Test
    void sectionsAndNewOrdersAreIsolated() {
        draftService.save("MO1", "PERSONAL", bo(0, "{\"customerName\":\"Juan\"}"));
        draftService.save("MO1", "BANK", bo(0, "{\"clabe\":\"002115016003269411\"}"));
        AppInstallmentDraftVo newOrder = draftService.save("MO2", "PERSONAL",
            bo(0, "{\"customerName\":\"Maria\"}"));

        assertEquals(1, newOrder.getVersion());
        assertTrue(newOrder.getContent().contains("Maria"));
        assertEquals(2, draftService.list("MO1").size());
        assertEquals(1, draftService.list("MO2").size());
    }

    @Test
    void crossCustomerIsNotFoundForReadAndWrite() {
        doReturn(8L).when(draftService).currentUserId();

        assertThrows(ServiceException.class, () -> draftService.get("MO1", "PERSONAL"));
        assertThrows(ServiceException.class, () -> draftService.save("MO1", "PERSONAL", bo(0, "{}")));
        assertThrows(ServiceException.class, () -> draftService.list("MO1"));
    }

    @Test
    void pendingOrUnknownFormalSubmissionMakesDraftReadOnly() {
        AppInstallmentDraftVo saved = draftService.save("MO1", "PERSONAL", bo(0, "{\"customerName\":\"Juan\"}"));
        MallInstallmentSubmission submission = submission("UNKNOWN");
        submissionMapper.insert(submission);

        assertTrue(draftService.get("MO1", "PERSONAL").getReadOnly());
        assertThrows(ServiceException.class, () -> draftService.save("MO1", "PERSONAL",
            bo(saved.getVersion(), "{\"customerName\":\"Changed\"}")));
    }

    @Test
    void rejectedSubmissionAllowsCorrectionButSignedContractStillBlocksOrdinaryEdit() {
        AppInstallmentDraftVo saved = draftService.save("MO1", "PERSONAL", bo(0, "{\"customerName\":\"Juan\"}"));
        submissionMapper.insert(submission("REJECTED"));
        RemoteCreditJourneyVo credit = new RemoteCreditJourneyVo();
        credit.setMallOrderNo("MO1");
        credit.setCreditApplyNo("CA1");
        credit.setContractStatus("SIGNED");
        when(mallCreditService.queryInstallmentJourney(org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.eq(7L))).thenReturn(credit);

        assertTrue(draftService.get("MO1", "PERSONAL").getReadOnly());
        assertThrows(ServiceException.class, () -> draftService.save("MO1", "PERSONAL",
            bo(saved.getVersion(), "{\"customerName\":\"Changed\"}")));
    }

    @Test
    void revisionPendingContractStillBlocksOrdinaryDraftEdit() {
        AppInstallmentDraftVo saved = draftService.save("MO1", "PERSONAL", bo(0, "{\"customerName\":\"Juan\"}"));
        submissionMapper.insert(submission("REJECTED"));
        RemoteCreditJourneyVo credit = new RemoteCreditJourneyVo();
        credit.setMallOrderNo("MO1");
        credit.setCreditApplyNo("CA1");
        credit.setContractStatus("REVISION_PENDING");
        when(mallCreditService.queryInstallmentJourney(org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.eq(7L))).thenReturn(credit);

        assertTrue(draftService.get("MO1", "PERSONAL").getReadOnly());
        assertThrows(ServiceException.class, () -> draftService.save("MO1", "PERSONAL",
            bo(saved.getVersion(), "{\"customerName\":\"Ordinary Edit\"}")));
    }

    @Test
    void disabledJourneyRejectsOnlyNewJourneyAndPreservesExistingDraftRecovery() {
        AppInstallmentDraftVo saved = draftService.save("MO1", "PERSONAL", bo(0, "{\"customerName\":\"Juan\"}"));
        MallInstallmentProperties properties = context.getBean(MallInstallmentProperties.class);
        properties.getJourney().setEnabled(false);

        AppInstallmentDraftVo updated = draftService.save("MO1", "PERSONAL",
            bo(saved.getVersion(), "{\"customerName\":\"Juan Updated\"}"));
        assertEquals(2, updated.getVersion());
        assertEquals(1, draftService.save("MO1", "BANK", bo(0, "{\"clabe\":\"002115016003269411\"}"))
            .getVersion());
        assertThrows(ServiceException.class, () -> draftService.save("MO2", "PERSONAL",
            bo(0, "{\"customerName\":\"New Journey\"}")));
        assertEquals(0, draftService.get("MO2", "PERSONAL").getVersion());
    }

    @Test
    void databaseUniqueConstraintAndOptimisticLockAreEffective() {
        draftService.save("MO1", "PERSONAL", bo(0, "{\"customerName\":\"Juan\"}"));
        MallInstallmentDraft duplicate = new MallInstallmentDraft();
        duplicate.setDraftId(999L);
        duplicate.setOrderId(1L);
        duplicate.setUserId(7L);
        duplicate.setSection("PERSONAL");
        duplicate.setContent("{}");
        duplicate.setVersion(1);
        assertThrows(DuplicateKeyException.class, () -> draftMapper.insert(duplicate));

        MallInstallmentDraft left = draftMapper.selectOne(null);
        MallInstallmentDraft right = draftMapper.selectOne(null);
        left.setContent("{\"version\":\"left\"}");
        right.setContent("{\"version\":\"right\"}");
        assertEquals(1, draftMapper.updateById(left));
        assertEquals(0, draftMapper.updateById(right));
        assertEquals(2, draftMapper.selectById(left.getDraftId()).getVersion());
    }

    @Test
    void submissionRequestKeyAndVersionChecksAreEffective() {
        submissionMapper.insert(submission("PENDING"));
        MallInstallmentSubmission duplicate = submission("PENDING");
        duplicate.setSubmissionId(51L);
        assertThrows(DuplicateKeyException.class, () -> submissionMapper.insert(duplicate));

        JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            () -> jdbc.update("UPDATE mall_installment_submission SET version=-1 WHERE submission_id=50"));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            () -> jdbc.update("INSERT INTO mall_installment_draft(draft_id,order_id,user_id,section,content,version) "
                + "VALUES(60,1,7,'BANK','{}',-1)"));
    }

    private AppInstallmentDraftSaveBo bo(int version, String content) {
        AppInstallmentDraftSaveBo bo = new AppInstallmentDraftSaveBo();
        bo.setVersion(version);
        bo.setContent(content);
        return bo;
    }

    private MallInstallmentSubmission submission(String status) {
        MallInstallmentSubmission submission = new MallInstallmentSubmission();
        submission.setSubmissionId(50L);
        submission.setOrderId(1L);
        submission.setOrderNo("MO1");
        submission.setUserId(7L);
        submission.setRequestId("REQ1");
        submission.setCreditApplyNo("CA1");
        submission.setRequestPayload("encrypted-test-payload");
        submission.setPayloadHash("a".repeat(64));
        submission.setStatus(status);
        submission.setVersion(0);
        return submission;
    }

    private void seedOrder(JdbcTemplate jdbc, Long id, String orderNo, Long userId) {
        jdbc.update("INSERT INTO mall_order(order_id,order_no,user_id,pay_type,status,credit_apply_no,del_flag) "
            + "VALUES(?,?,?,?,?,?,'0')", id, orderNo, userId, "INSTALLMENT", "PENDING_CREDIT", "CA1");
    }

    private static void resetSchema(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP ALL OBJECTS");
        List.of(MallOrder.class, MallInstallmentDraft.class, MallInstallmentSubmission.class)
            .forEach(type -> createTable(jdbc, type));
        jdbc.execute("ALTER TABLE mall_installment_draft ADD CONSTRAINT uk_h2_draft UNIQUE(order_id,user_id,section)");
        jdbc.execute("ALTER TABLE mall_installment_draft ADD CONSTRAINT ck_h2_draft_version CHECK(version >= 0)");
        jdbc.execute("ALTER TABLE mall_installment_submission ADD CONSTRAINT uk_h2_submit UNIQUE(order_no,request_id)");
        jdbc.execute("ALTER TABLE mall_installment_submission ADD CONSTRAINT ck_h2_submit_version CHECK(version >= 0)");
    }

    private static void createTable(JdbcTemplate jdbc, Class<?> entityType) {
        String table = entityType.getAnnotation(TableName.class).value();
        List<Field> fields = new ArrayList<>();
        for (Class<?> type = entityType; type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                    continue;
                }
                TableField tableField = field.getAnnotation(TableField.class);
                if (tableField == null || tableField.exist()) {
                    fields.add(field);
                }
            }
        }
        jdbc.execute("CREATE TABLE " + table + " (" + fields.stream()
            .map(AppInstallmentDraftH2IntegrationTest::columnDefinition).reduce((a, b) -> a + "," + b).orElseThrow() + ")");
    }

    private static String columnDefinition(Field field) {
        TableId tableId = field.getAnnotation(TableId.class);
        TableField tableField = field.getAnnotation(TableField.class);
        String column = tableId != null && !tableId.value().isBlank() ? tableId.value()
            : tableField != null && !tableField.value().isBlank() ? tableField.value() : underscore(field.getName());
        String type = sqlType(field.getType(), field.getName());
        return column + " " + type + (tableId != null ? " PRIMARY KEY" : "")
            + ("delFlag".equals(field.getName()) ? " DEFAULT '0'" : "")
            + ("version".equals(field.getName()) ? " DEFAULT 0" : "");
    }

    private static String sqlType(Class<?> type, String fieldName) {
        if (type == Long.class || type == long.class) {
            return "BIGINT";
        }
        if (type == Integer.class || type == int.class) {
            return "INT";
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
        throw new IllegalArgumentException("不支持的H2字段类型:" + type);
    }

    private static String underscore(String value) {
        return value.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
    }

    @Configuration(proxyBeanMethods = false)
    @MapperScan("com.folypay.mall.mapper")
    static class TestConfig {

        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(JDBC_URL, "sa", "");
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
                .setDbConfig(new GlobalConfig.DbConfig())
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
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }

        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }

        @Bean
        MallCreditService mallCreditService() {
            return Mockito.mock(MallCreditService.class);
        }

        @Bean
        AppInstallmentOrderAccess orderAccess(com.folypay.mall.mapper.MallOrderMapper orderMapper) {
            return new AppInstallmentOrderAccess(orderMapper);
        }

        @Bean
        MallInstallmentProperties installmentProperties() {
            MallInstallmentProperties properties = new MallInstallmentProperties();
            properties.getJourney().setEnabled(true);
            return properties;
        }

        @Bean
        AppInstallmentDraftServiceImpl draftService(AppInstallmentOrderAccess orderAccess,
                                                     MallInstallmentDraftMapper draftMapper,
                                                     MallInstallmentSubmissionMapper submissionMapper,
                                                     MallCreditService mallCreditService,
                                                     MallInstallmentProperties installmentProperties,
                                                     JsonMapper jsonMapper) {
            return new AppInstallmentDraftServiceImpl(orderAccess, draftMapper, submissionMapper,
                mallCreditService, installmentProperties, jsonMapper);
        }
    }
}
