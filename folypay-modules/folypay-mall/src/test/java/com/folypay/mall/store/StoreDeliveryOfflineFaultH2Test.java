package com.folypay.mall.store;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.core.utils.SpringUtils;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.service.impl.AppOrderServiceImpl;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.domain.StoreOperationAudit;
import com.folypay.mall.store.domain.StoreOutbox;
import com.folypay.mall.store.mapper.*;
import com.folypay.mall.store.service.*;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.mybatis.spring.annotation.MapperScan;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 使用真实 H2/MyBatis 事务和 Spring afterCommit 验证门店交付故障恢复，不连接真实外部渠道。 */
class StoreDeliveryOfflineFaultH2Test {
    private static final String URL = "jdbc:h2:mem:store_delivery_fault;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";
    private static final String VIN = "1M8GDM9AXKP042788";
    private static final String TOKEN = "confirm-token";

    private AnnotationConfigApplicationContext context;
    private StoreDeliveryService deliveryService;
    private StoreOrderService orderService;
    private StoreEvidenceService evidenceService;
    private MallOrderMapper orderMapper;
    private StoreEvidenceMapper evidenceMapper;
    private StoreDeliveryRequestMapper deliveryMapper;
    private StoreOutboxMapper outboxMapper;
    private StoreOperationAuditMapper auditMapper;
    private JdbcTemplate jdbc;
    private IMallOrderService mallOrderService;
    private FoalOutboxService foalOutboxService;
    private ControllableChannelAdapter adapter;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(TestConfig.class);
        jdbc = context.getBean(JdbcTemplate.class);
        resetSchema(jdbc);
        orderMapper = context.getBean(MallOrderMapper.class);
        evidenceMapper = context.getBean(StoreEvidenceMapper.class);
        deliveryMapper = context.getBean(StoreDeliveryRequestMapper.class);
        outboxMapper = context.getBean(StoreOutboxMapper.class);
        auditMapper = context.getBean(StoreOperationAuditMapper.class);
        deliveryService = context.getBean(StoreDeliveryService.class);
        orderService = context.getBean(StoreOrderService.class);
        evidenceService = context.getBean(StoreEvidenceService.class);
        mallOrderService = context.getBean(IMallOrderService.class);
        foalOutboxService = context.getBean(FoalOutboxService.class);
        adapter = context.getBean(ControllableChannelAdapter.class);
        when(context.getBean(StoreAccessService.class).require(anyString()))
            .thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        when(mallOrderService.deliver(anyLong())).thenAnswer(invocation -> {
            orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
                .set(MallOrder::getStatus, "REPAYING")
                .set(MallOrder::getBillNo, "BILL-1")
                .set(MallOrder::getRepayStartTime, LocalDateTime.now())
                .eq(MallOrder::getOrderId, invocation.getArgument(0)));
            return true;
        });
        when(mallOrderService.reconcileLoan(anyLong())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        if (context != null) context.close();
    }

    @Test
    void internalDeliveryCommitsAfterCommitStatusAndDuplicateNeverTriggersSecondCredit() {
        seed("STORE_PC");
        StoreWorkbenchModels.DeliveryCommand command = command();

        StoreWorkbenchModels.DeliveryResponse first = deliveryService.confirm("MO1", command);
        assertEquals("ACCEPTED", first.getStatus());
        MallOrder order = orderMapper.selectById(1L);
        assertEquals("REPAYING", order.getStatus());
        assertEquals("BILL-1", order.getBillNo());
        assertEquals("DR1", order.getLoanRequestId());
        StoreDeliveryRequest delivery = delivery("DR1");
        assertEquals("SUCCESS", delivery.getCurrentStatus());
        StoreOutbox outbox = outboxMapper.selectOne(QueryBuilder.lambda(StoreOutbox.class)
            .eq(StoreOutbox::getEventId, "STORE_DELIVERY:DR1").build());
        assertEquals("DONE", outbox.getStatus());
        assertTrue(auditMapper.selectCount(QueryBuilder.lambda(StoreOperationAudit.class)
            .eq(StoreOperationAudit::getOrderId, 1L).build()) >= 2);
        verify(mallOrderService, times(1)).deliver(1L);
        assertEquals(0, adapter.prepareDeliveryCount);

        StoreWorkbenchModels.DeliveryResponse duplicate = deliveryService.confirm("MO1", command);
        assertEquals("SUCCESS", duplicate.getStatus());
        verify(mallOrderService, times(1)).deliver(1L);
        assertEquals(1, deliveryMapper.selectCount(null));
    }

    @Test
    void foalDeliveryPersistsRequestBeforeCommitAndQueuesNotificationAfterFactIsConfirmed() {
        seed("FOAL");
        adapter.vehicleMatches = true;
        adapter.confirmResult = "SUCCESS";

        deliveryService.confirm("MO1", command());

        assertEquals(1, adapter.prepareDeliveryCount);
        assertEquals(1, adapter.validateVehicleCount);
        assertEquals(1, adapter.confirmDeliveryCount);
        verify(foalOutboxService).enqueueVehicleDelivered(eq("MO1"), eq("DR1"), any());
        assertEquals("SUCCESS", delivery("DR1").getCurrentStatus());
        assertEquals("DONE", outboxMapper.selectOne(QueryBuilder.lambda(StoreOutbox.class)
            .eq(StoreOutbox::getEventId, "STORE_DELIVERY:DR1").build()).getStatus());
    }

    @Test
    void foalConfirmTransportFailureLeavesUnknownFactThenSnailJobRecoversByQueryOnce() {
        seed("FOAL");
        adapter.vehicleMatches = true;
        adapter.confirmResult = "THROW";

        deliveryService.confirm("MO1", command());

        StoreDeliveryRequest unknown = delivery("DR1");
        assertEquals("PROCESSING", unknown.getCurrentStatus());
        assertEquals("REMOTE_RESULT_UNKNOWN", unknown.getRecoveryReason());
        assertEquals("CREDIT_APPROVED", orderMapper.selectById(1L).getStatus());
        verify(mallOrderService, never()).deliver(anyLong());

        adapter.confirmResult = "SUCCESS";
        adapter.queryResult = "SUCCESS";
        assertEquals(1, deliveryService.recoverPending(10));
        assertEquals("SUCCESS", delivery("DR1").getCurrentStatus());
        assertEquals("REPAYING", orderMapper.selectById(1L).getStatus());
        verify(mallOrderService, times(1)).deliver(1L);
        assertEquals(1, adapter.confirmDeliveryCount);
        assertEquals(1, adapter.queryDeliveryCount);
        assertEquals(0, deliveryService.recoverPending(10));
        verify(mallOrderService, times(1)).deliver(1L);
    }

    @Test
    void auditJoinsCallerTransactionWhileIndependentFailureAuditSurvivesRollback() {
        StoreAuditService auditService = context.getBean(StoreAuditService.class);
        PlatformTransactionManager transactionManager = context.getBean(PlatformTransactionManager.class);
        org.springframework.transaction.support.TransactionTemplate template =
            new org.springframework.transaction.support.TransactionTemplate(transactionManager);

        assertThrows(IllegalStateException.class, () -> template.executeWithoutResult(status -> {
            auditService.record(new StoreSession(10L, 2L, Set.of("store:*")), 1L, "REQ-1",
                "ORDER_VIEW_SENSITIVE", null, null, "PENDING_CREDIT", null, "view full customer contact");
            auditService.recordIndependent(new StoreSession(null, 2L, Set.of()), 1L, null,
                "VIN_VALIDATE_FAIL", null, null, "FAILED", null, "FOAL_VEHICLE_VERIFICATION_FAILED");
            throw new IllegalStateException("rollback caller transaction");
        }));

        List<StoreOperationAudit> audits = auditMapper.selectList(QueryBuilder.lambda(StoreOperationAudit.class)
            .eq(StoreOperationAudit::getOrderId, 1L).build());
        assertEquals(1, audits.size());
        assertEquals("VIN_VALIDATE_FAIL", audits.getFirst().getAction());
    }

    private void seed(String source) {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setStoreId(2L);
        order.setEmployeeId(10L);
        order.setUserId(10L);
        order.setSource(source);
        order.setStatus("CREDIT_APPROVED");
        order.setPayType("INSTALLMENT");
        order.setTotalAmount(new BigDecimal("10000"));
        order.setDownPayment(new BigDecimal("2000"));
        order.setInstallmentAmount(new BigDecimal("8000"));
        order.setInstallmentTerm(12);
        order.setCurrency("MXN");
        order.setCreditContractNo("CC1");
        order.setVehicleVin(VIN);
        order.setCreateTime(LocalDateTime.now());
        orderMapper.insert(order);

        StoreEvidence evidence = new StoreEvidence();
        evidence.setEvidenceId(8L);
        evidence.setOrderId(1L);
        evidence.setVersion(3);
        evidence.setStatus("LOCKED");
        evidence.setVin(VIN);
        evidence.setEmergencyContactName("Contact");
        evidence.setEmergencyContactPhone("5550000000");
        evidence.setAuthorizationConfirmed(true);
        evidence.setImagesJson(allImagesJson());
        evidence.setConfirmationTokenHash(DigestUtil.sha256Hex(TOKEN));
        evidence.setCreateTime(LocalDateTime.now());
        evidenceMapper.insert(evidence);
    }

    private StoreWorkbenchModels.DeliveryCommand command() {
        StoreWorkbenchModels.DeliveryCommand command = new StoreWorkbenchModels.DeliveryCommand();
        command.setDeliveryRequestId("DR1");
        command.setEvidenceVersion(3);
        command.setConfirmationToken(TOKEN);
        return command;
    }

    private StoreDeliveryRequest delivery(String requestId) {
        return deliveryMapper.selectOne(QueryBuilder.lambda(StoreDeliveryRequest.class)
            .eq(StoreDeliveryRequest::getOrderId, 1L)
            .eq(StoreDeliveryRequest::getDeliveryRequestId, requestId).build());
    }

    private static String allImagesJson() {
        List<String> pairs = new ArrayList<>();
        for (String type : List.of("VIN", "STAMP", "FRONT", "REAR", "LEFT", "RIGHT")) {
            pairs.add("\"" + type + "\":\"oss://store/evidence/MO1/" + type
                + "/0123456789abcdef0123456789abcdef.enc\"");
        }
        return "{" + String.join(",", pairs) + "}";
    }

    private static void resetSchema(JdbcTemplate jdbc) {
        jdbc.execute("DROP ALL OBJECTS");
        for (Class<?> type : List.of(MallOrder.class, StoreEvidence.class, StoreDeliveryRequest.class,
            StoreOutbox.class, StoreOperationAudit.class)) {
            TableName tableName = type.getAnnotation(TableName.class);
            List<String> columns = new ArrayList<>();
            for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) continue;
                    TableField tableField = field.getAnnotation(TableField.class);
                    if (tableField != null && !tableField.exist()) continue;
                    TableId tableId = field.getAnnotation(TableId.class);
                    String column = tableId != null && !tableId.value().isBlank() ? tableId.value()
                        : tableField != null && !tableField.value().isBlank() ? tableField.value()
                        : field.getName().replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
                    String sqlType;
                    if (field.getType() == Long.class || field.getType() == long.class) sqlType = "BIGINT";
                    else if (field.getType() == Integer.class || field.getType() == int.class) sqlType = "INT";
                    else if (field.getType() == BigDecimal.class) sqlType = "DECIMAL(38,10)";
                    else if (field.getType() == LocalDateTime.class) sqlType = "TIMESTAMP";
                    else if (field.getType() == Boolean.class || field.getType() == boolean.class) sqlType = "BOOLEAN";
                    else if (field.getType() == String.class) sqlType = "VARCHAR(10000)";
                    else throw new IllegalArgumentException("Unsupported H2 field " + field);
                    columns.add(column + " " + sqlType
                        + (tableId != null ? " PRIMARY KEY" : "")
                        + ("delFlag".equals(field.getName()) ? " DEFAULT '0'" : "")
                        + ("version".equals(field.getName()) ? " DEFAULT 0" : ""));
                }
            }
            jdbc.execute("CREATE TABLE " + tableName.value() + " (" + String.join(", ", columns) + ")");
        }
        jdbc.execute("CREATE UNIQUE INDEX uk_h2_delivery_order_request ON store_delivery_request(order_id, delivery_request_id)");
        jdbc.execute("CREATE UNIQUE INDEX uk_h2_evidence_version ON store_evidence(order_id, version)");
        jdbc.execute("CREATE UNIQUE INDEX uk_h2_order_no ON mall_order(order_no)");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    @MapperScan({"com.folypay.mall.mapper", "com.folypay.mall.store.mapper"})
    static class TestConfig {
        @Bean DataSource dataSource() { return new DriverManagerDataSource(URL, "sa", ""); }
        @Bean JdbcTemplate jdbc(DataSource ds) { return new JdbcTemplate(ds); }
        @Bean SpringUtils springUtils() { return new SpringUtils(); }
        @Bean PlatformTransactionManager transactionManager(DataSource ds) { return new DataSourceTransactionManager(ds); }
        @Bean JsonMapper jsonMapper() { return JsonMapper.builder().build(); }
        @Bean StoreWorkbenchProperties properties() { return new StoreWorkbenchProperties(); }
        @Bean StoreAccessService accessService() { return Mockito.mock(StoreAccessService.class); }
        @Bean AppOrderServiceImpl appOrderService() { return Mockito.mock(AppOrderServiceImpl.class); }
        @Bean IMallOrderService mallOrderService() { return Mockito.mock(IMallOrderService.class); }
        @Bean FoalOutboxService foalOutboxService() { return Mockito.mock(FoalOutboxService.class); }
        @Bean ControllableChannelAdapter adapter() { return new ControllableChannelAdapter(); }
        @Bean StoreAuditService auditService(StoreOperationAuditMapper mapper) { return new StoreAuditService(mapper); }
        @Bean SqlSessionFactory sqlSessionFactory(DataSource ds) throws Exception {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
                .setDbConfig(new GlobalConfig.DbConfig()).setSqlInjector(new DefaultSqlInjector()));
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(ds);
            factory.setConfiguration(configuration);
            MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
            interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
            factory.setPlugins(interceptor);
            return factory.getObject();
        }
        @Bean MallPurchaseProcessMapper purchaseProcessMapper() { return Mockito.mock(MallPurchaseProcessMapper.class); }
        @Bean MallCollectionOrderMapper collectionMapper() { return Mockito.mock(MallCollectionOrderMapper.class); }
        @Bean MallOrderDeliveryMapper purchaseDeliveryMapper() { return Mockito.mock(MallOrderDeliveryMapper.class); }
        @Bean StoreOrderService orderService(DataSource ds, StoreAccessService access, StoreOrderRequestMapper requests,
                                             MallOrderMapper orders, MallPurchaseProcessMapper processMapper,
                                             MallOrderItemMapper itemMapper, MallCollectionOrderMapper collectionMapper,
                                             MallOrderDeliveryMapper purchaseDeliveryMapper, IMallOrderService mall,
                                             AppOrderServiceImpl app, StoreAuditService audits,
                                             StoreWorkbenchProperties props, ControllableChannelAdapter adapter,
                                             PlatformTransactionManager tx) {
            StoreOrderService service = new StoreOrderService(access, requests, orders, processMapper, itemMapper,
                collectionMapper, purchaseDeliveryMapper, mall, app, audits, props, List.of(adapter));
            org.springframework.test.util.ReflectionTestUtils.setField(service, "transactionManager", tx);
            return service;
        }
        @Bean StoreEvidenceService evidenceService(StoreAccessService access, StoreOrderService orders,
                                                    StoreEvidenceMapper evidence, StoreWorkbenchProperties props,
                                                    StoreAuditService audits, JsonMapper json,
                                                    ControllableChannelAdapter adapter,
                                                    MallCollectionOrderMapper collectionMapper) {
            return new StoreEvidenceService(access, orders, evidence, props, audits, json,
                List.of(adapter), collectionMapper);
        }
        @Bean StoreDeliveryService deliveryService(DataSource ds, StoreAccessService access, StoreOrderService orders,
                                                    StoreEvidenceService evidence, StoreEvidenceMapper evidenceMapper,
                                                    StoreDeliveryRequestMapper deliveries, StoreOutboxMapper outbox,
                                                    MallOrderMapper ordersMapper, IMallOrderService mall,
                                                    StoreAuditService audits, ControllableChannelAdapter adapter,
                                                    FoalOutboxService foalOutbox, PlatformTransactionManager tx,
                                                    StoreWorkbenchProperties props) {
            StoreDeliveryService service = new StoreDeliveryService(access, orders, evidence, evidenceMapper, deliveries,
                outbox, ordersMapper, mall, audits, List.of(adapter), foalOutbox, props);
            org.springframework.test.util.ReflectionTestUtils.setField(service, "transactionManager", tx);
            return service;
        }
    }

    static class ControllableChannelAdapter implements StoreChannelAdapter {
        String confirmResult = "SUCCESS";
        String queryResult = "SUCCESS";
        boolean vehicleMatches = true;
        int validateVehicleCount;
        int prepareDeliveryCount;
        int confirmDeliveryCount;
        int queryDeliveryCount;

        @Override public String channel() { return "FOAL"; }
        @Override public com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo authenticateEmployee(
            com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo request) { return null; }
        @Override public boolean validateVehicle(String orderNo, String vin) {
            validateVehicleCount++;
            return vehicleMatches;
        }
        @Override public void validateOrderPrerequisites(Long goodsId, Long storeId, Long employeeId) { }
        @Override public void prepareOrder(String orderNo, String requestId) { }
        @Override public StoreChannelResult createOrder(String orderNo, String requestId) { return result("NOT_REQUIRED"); }
        @Override public void prepareDelivery(String orderNo, String deliveryRequestId) { prepareDeliveryCount++; }
        @Override public StoreChannelResult confirmDelivery(String orderNo, String deliveryRequestId) {
            confirmDeliveryCount++;
            if ("THROW".equals(confirmResult)) throw new IllegalStateException("synthetic FOAL timeout");
            return result(confirmResult);
        }
        @Override public StoreChannelResult queryDelivery(String orderNo, String deliveryRequestId) {
            queryDeliveryCount++;
            return result(queryResult);
        }
        private StoreChannelResult result(String status) {
            StoreChannelResult result = new StoreChannelResult();
            result.setStatus(status);
            return result;
        }
    }
}
