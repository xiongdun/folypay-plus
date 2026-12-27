package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/** 验证同一事务内新插入的 Outbox 记录可被 markSubmitted 读取并更新。 */
@SpringJUnitConfig(CreditOutboxMarkSubmittedTransactionH2Test.H2Config.class)
class CreditOutboxMarkSubmittedTransactionH2Test {

    @Autowired
    private DataSource dataSource;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private CreditOutboxEventMapper outboxEventMapper;
    @Autowired
    private CreditOutboxEventServiceImpl outboxEventService;

    @BeforeEach
    void resetTable() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("drop table if exists credit_outbox_event");
        jdbc.execute("""
            create table credit_outbox_event (
              outbox_id bigint primary key, event_id varchar(160), event_type varchar(64),
              aggregate_type varchar(64), aggregate_id varchar(64), scene_code varchar(32),
              request_id varchar(64), context_version varchar(64), payload_data clob, payload_hash varchar(64),
              decision_id bigint, result_payload clob, publish_status varchar(32),
              retry_count int, max_retry_count int, available_time timestamp, next_retry_time timestamp,
              last_retry_time timestamp, published_time timestamp, last_error varchar(2000),
              version int, remark varchar(500), del_flag char(1) default '0',
              create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp)
            """);
    }

    @Test
    void markSubmittedReadsUncommittedOutboxInsertInSameTransactionalContext() {
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(2137103672107700226L);
        event.setEventId("LOAN:LA2137103633671098369");
        event.setEventType("RISK_DECISION_REQUEST");
        event.setAggregateType("LOAN");
        event.setAggregateId("2137103633713041410");
        event.setSceneCode("LOAN");
        event.setRequestId("LA2137103633671098369");
        event.setPayloadData("{}");
        event.setPayloadHash("hash");
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        event.setMaxRetryCount(20);
        event.setVersion(0);
        event.setDelFlag("0");

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            outboxEventMapper.insert(event);
            outboxEventService.markSubmitted(event.getOutboxId(), 213710367244162050L);
        });

        CreditOutboxEvent saved = outboxEventMapper.selectById(event.getOutboxId());
        assertEquals("PROCESSING", saved.getPublishStatus());
        assertEquals(213710367244162050L, saved.getDecisionId());
        assertEquals(1, saved.getVersion());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    @MapperScan(basePackageClasses = CreditOutboxEventMapper.class)
    static class H2Config {

        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(
                "jdbc:h2:mem:credit_outbox_tx;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
                "sa", "");
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
                .setDbConfig(new GlobalConfig.DbConfig()).setSqlInjector(new DefaultSqlInjector()));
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

        @Bean
        CreditOutboxEventServiceImpl outboxEventService(CreditOutboxEventMapper outboxEventMapper) {
            return new CreditOutboxEventServiceImpl(outboxEventMapper, mock(RiskDecisionRequestFactory.class),
                new JsonMapper());
        }
    }
}
