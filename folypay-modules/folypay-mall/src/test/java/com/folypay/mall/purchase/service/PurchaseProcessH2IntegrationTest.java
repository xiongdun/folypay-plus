package com.folypay.mall.purchase.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.domain.MallPurchaseProcessEvent;
import com.folypay.mall.purchase.domain.MallVisitPass;
import com.folypay.mall.purchase.domain.bo.PurchaseProcessCreateBo;
import com.folypay.mall.purchase.domain.bo.PurchaseTargetUpdateBo;
import com.folypay.mall.purchase.domain.bo.StoreVisitVerifyBo;
import com.folypay.mall.purchase.domain.vo.PurchaseProcessVo;
import com.folypay.mall.purchase.domain.vo.StoreVisitVo;
import com.folypay.mall.purchase.domain.vo.VisitPassVo;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.purchase.mapper.MallStoreVisitMapper;
import com.folypay.mall.purchase.mapper.MallVisitPassMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

class PurchaseProcessH2IntegrationTest {

    private static final String URL = "jdbc:h2:mem:purchase_process;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
    private static final long CUSTOMER = 7L;
    private static final long STORE = 301L;
    private static final long GOODS = 9001L;

    private AnnotationConfigApplicationContext context;
    private AppPurchaseProcessService service;
    private StoreVisitService visitService;
    private StoreAccessService accessService;
    private MallStoreMapper storeMapper;
    private MallGoodsMapper goodsMapper;
    private JdbcTemplate jdbc;
    private MallPurchaseProperties purchaseProperties;

    @BeforeEach
    void setUp() throws Exception {
        DataSource dataSource = new DriverManagerDataSource(URL, "sa", "");
        try (Connection connection = dataSource.getConnection()) {
            jdbc = new JdbcTemplate(dataSource);
            jdbc.execute("drop all objects");
            jdbc.execute("create table mall_order (order_id bigint primary key, status varchar(32))");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("postgres", false)));
        }
        context = new AnnotationConfigApplicationContext(TestConfig.class);
        service = Mockito.spy(context.getBean(AppPurchaseProcessService.class));
        doReturn(CUSTOMER).when(service).currentUserId();
        visitService = context.getBean(StoreVisitService.class);
        accessService = context.getBean(StoreAccessService.class);
        storeMapper = context.getBean(MallStoreMapper.class);
        goodsMapper = context.getBean(MallGoodsMapper.class);
        jdbc = context.getBean(JdbcTemplate.class);
        purchaseProperties = context.getBean(MallPurchaseProperties.class);
        mockStoreAndGoods(STORE, GOODS);
        mockStoreAndGoods(302L, 9002L);
        when(accessService.require("store:visit:verify")).thenReturn(new StoreSession(55L, STORE, Set.of("store:visit:verify")));
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void createIsIdempotentAndSameRequestWithDifferentContentIsRejected() {
        PurchaseProcessVo first = service.create(createBo("REQ-1"));
        PurchaseProcessVo repeat = service.create(createBo("REQ-1"));

        assertEquals(first.getProcessId(), repeat.getProcessId());
        assertEquals("ACTIVE", first.getLifecycleStatus());
        assertEquals("INTENT", first.getCurrentStage());
        assertEquals(1, count("mall_purchase_process"));
        assertEquals(1, count("mall_purchase_process_event"));

        PurchaseProcessCreateBo changed = createBo("REQ-1");
        changed.setTargetStoreId(302L);
        assertThrows(ServiceException.class, () -> service.create(changed));
        assertEquals(1, count("mall_purchase_process"));
    }

    @Test
    void changingStoreInvalidatesOldPassAndKeepsHistory() {
        PurchaseProcessVo process = service.create(createBo("REQ-1"));
        VisitPassVo oldPass = service.generateVisitPass(process.getProcessNo());
        assertEquals(1, oldPass.getGeneration());

        PurchaseTargetUpdateBo target = new PurchaseTargetUpdateBo();
        target.setRequestId("TARGET-1");
        target.setTargetStoreId(302L);
        target.setTargetGoodsId(9002L);
        PurchaseProcessVo changed = service.changeTarget(process.getProcessNo(), target);
        assertEquals(302L, changed.getTargetStoreId());

        PurchaseProcessVo repeat = service.changeTarget(process.getProcessNo(), target);
        assertEquals(changed.getVersion(), repeat.getVersion());
        VisitPassVo newPass = service.generateVisitPass(process.getProcessNo());
        assertEquals(2, newPass.getGeneration());
        assertNotEquals(oldPass.getPassCode(), newPass.getPassCode());

        StoreVisitVerifyBo verifyOld = verifyBo(oldPass.getPassCode(), "VERIFY-OLD");
        when(accessService.require("store:visit:verify")).thenReturn(new StoreSession(56L, 302L, Set.of()));
        assertThrows(ServiceException.class, () -> visitService.verify(process.getProcessNo(), verifyOld));
        assertEquals(0, count("mall_store_visit"));
    }

    @Test
    void staffVerificationConsumesPassOnceAndReplayReturnsSameVisit() {
        PurchaseProcessVo process = service.create(createBo("REQ-1"));
        VisitPassVo pass = service.generateVisitPass(process.getProcessNo());
        StoreVisitVo visit = visitService.verify(process.getProcessNo(), verifyBo(pass.getPassCode(), "VERIFY-1"));

        assertEquals(55L, visit.getEmployeeId());
        assertEquals(STORE, visit.getStoreId());
        MallPurchaseProcess stored = processMapper().lambda()
            .eq(MallPurchaseProcess::getProcessNo, process.getProcessNo()).one();
        assertEquals("AT_STORE", stored.getCurrentStage());
        assertEquals(visit.getVisitId(), stored.getVisitId());

        StoreVisitVo replay = visitService.verify(process.getProcessNo(), verifyBo(pass.getPassCode(), "VERIFY-1"));
        assertEquals(visit.getVisitId(), replay.getVisitId());
        assertEquals(1, count("mall_store_visit"));
        StoreVisitVerifyBo secondRequest = verifyBo(pass.getPassCode(), "VERIFY-2");
        assertThrows(ServiceException.class, () -> visitService.verify(process.getProcessNo(), secondRequest));
        assertThrows(ServiceException.class, () -> service.generateVisitPass(process.getProcessNo()));
    }

    @Test
    void expiredPassAndWrongStoreCannotVerify() {
        PurchaseProcessVo process = service.create(createBo("REQ-1"));
        VisitPassVo pass = service.generateVisitPass(process.getProcessNo());
        when(accessService.require("store:visit:verify")).thenReturn(new StoreSession(56L, 302L, Set.of()));
        assertThrows(ServiceException.class,
            () -> visitService.verify(process.getProcessNo(), verifyBo(pass.getPassCode(), "VERIFY-1")));
        when(accessService.require("store:visit:verify")).thenReturn(new StoreSession(55L, STORE, Set.of()));
        jdbc.update("update mall_visit_pass set expires_at=? where process_id=?",
            LocalDateTime.now().minusSeconds(1), process.getProcessId());
        assertThrows(ServiceException.class,
            () -> visitService.verify(process.getProcessNo(), verifyBo(pass.getPassCode(), "VERIFY-2")));
        assertEquals("INTENT", processMapper().selectById(process.getProcessId()).getCurrentStage());
        assertEquals(0, count("mall_store_visit"));
    }

    @Test
    void concurrentVerificationConsumesPassOnlyOnce() throws Exception {
        PurchaseProcessVo process = service.create(createBo("REQ-CONCURRENT"));
        VisitPassVo pass = service.generateVisitPass(process.getProcessNo());
        int workers = 8;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < workers; i++) {
            int index = i;
            results.add(pool.submit(() -> {
                start.await();
                try {
                    visitService.verify(process.getProcessNo(), verifyBo(pass.getPassCode(), "VERIFY-" + index));
                    return true;
                } catch (ServiceException exception) {
                    return false;
                }
            }));
        }
        start.countDown();
        int success = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) success++;
        }
        pool.shutdown();
        assertEquals(1, success);
        assertEquals(1, count("mall_store_visit"));
        assertEquals("AT_STORE", processMapper().selectById(process.getProcessId()).getCurrentStage());
    }

    @Test
    void concurrentCreateForSameRequestLeavesOnlyOneProcess() throws Exception {
        int workers = 8;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < workers; i++) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    return service.create(createBo("REQ-CONCURRENT-CREATE")).getProcessNo();
                } catch (RuntimeException exception) {
                    return null;
                }
            }));
        }
        start.countDown();
        java.util.Set<String> winners = new java.util.HashSet<>();
        for (Future<String> result : results) {
            String processNo = result.get();
            if (processNo != null) winners.add(processNo);
        }
        pool.shutdown();
        assertEquals(1, count("mall_purchase_process where create_request_id='REQ-CONCURRENT-CREATE'"));
        String stored = jdbc.queryForObject(
            "select process_no from mall_purchase_process where create_request_id='REQ-CONCURRENT-CREATE'", String.class);
        assertEquals(1, winners.size());
        assertTrue(winners.contains(stored));
    }

    @Test
    void disabledArrivalMethodCannotAdvanceProcessOrFinancialFacts() {
        PurchaseProcessVo process = service.create(createBo("REQ-METHOD"));
        VisitPassVo pass = service.generateVisitPass(process.getProcessNo());
        purchaseProperties.setEnabledArrivalMethods(List.of());
        when(accessService.require("store:visit:verify")).thenReturn(new StoreSession(55L, STORE, Set.of()));
        assertThrows(ServiceException.class,
            () -> visitService.verify(process.getProcessNo(), verifyBo(pass.getPassCode(), "VERIFY-1")));
        assertEquals("INTENT", processMapper().selectById(process.getProcessId()).getCurrentStage());
        assertEquals(0, count("mall_store_visit"));
        assertEquals(0, count("mall_collection_order"));
        assertEquals(0, count("mall_order_delivery"));
    }

    @Test
    void anotherEmployeeCanTakeOverWithoutChangingCustomerAndOtherCustomerCannotRead() {
        PurchaseProcessVo process = service.create(createBo("REQ-HANDOVER"));
        VisitPassVo pass = service.generateVisitPass(process.getProcessNo());
        when(accessService.require("store:visit:verify")).thenReturn(new StoreSession(55L, STORE, Set.of()));
        visitService.verify(process.getProcessNo(), verifyBo(pass.getPassCode(), "VERIFY-HANDOVER"));
        when(accessService.require("store:order:create")).thenReturn(new StoreSession(56L, STORE, Set.of()));
        assertEquals(56L, visitService.takeOver(process.getProcessNo(), "HANDOVER-1"));
        var current = processMapper().selectById(process.getProcessId());
        assertEquals(CUSTOMER, current.getCustomerUserId());
        assertEquals(56L, current.getCurrentEmployeeId());
        assertEquals(55L, context.getBean(com.folypay.mall.purchase.mapper.MallStoreVisitMapper.class)
            .selectById(current.getVisitId()).getEmployeeId());
        assertEquals(1, count("mall_purchase_process_event where event_type='STAFF_HANDOVER'"));

        doReturn(CUSTOMER + 1).when(service).currentUserId();
        assertThrows(ServiceException.class, () -> service.getMine(process.getProcessNo()));
        doReturn(CUSTOMER).when(service).currentUserId();
        when(accessService.require("store:order:create")).thenReturn(new StoreSession(56L, 999L, Set.of()));
        assertThrows(ServiceException.class, () -> visitService.takeOver(process.getProcessNo(), "HANDOVER-2"));
    }

    @Test
    void featureSwitchBlocksNewFlowButKeepsExistingFlowReadableAndReversible() {
        PurchaseProcessVo existing = service.create(createBo("REQ-SWITCH"));
        service.generateVisitPass(existing.getProcessNo());
        purchaseProperties.setEnabled(false);
        try {
            assertThrows(ServiceException.class, () -> service.create(createBo("REQ-SWITCH-BLOCKED")));
            assertThrows(ServiceException.class, () -> service.generateVisitPass(existing.getProcessNo()));
            assertEquals(existing.getProcessNo(), service.getMine(existing.getProcessNo()).getProcessNo());
            assertEquals(1, count("mall_purchase_process where create_request_id like 'REQ-SWITCH%'"));
        } finally {
            purchaseProperties.setEnabled(true);
        }
        assertNotNull(service.generateVisitPass(existing.getProcessNo()).getPassCode());
    }

    @Test
    void databaseEnforcesProcessRequestAndSingleCollectionSuccess() {
        service.create(createBo("REQ-1"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "insert into mall_purchase_process(process_id,process_no,customer_user_id,entry_type,target_store_id,"
                + "target_goods_id,create_request_id,create_request_hash,lifecycle_status,current_stage,version) "
                + "values(2,'PP2',?,?,?,?,?,?, 'ACTIVE','INTENT',0)",
            CUSTOMER, "APPOINTMENT_VISIT", STORE, GOODS, "REQ-1", "h".repeat(64)));
        String insert = "insert into mall_collection_order(collection_id,collection_no,order_id,order_no,"
            + "customer_user_id,store_id,source_type,channel,amount,currency,status,request_id,success_lock) "
            + "values(?,?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(insert, 1L, "C1", 100L, "MO100", CUSTOMER, STORE, "OFFLINE", "CASH", 100, "MXN",
            "SUCCESS", "R1", 100L);
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(insert, 2L, "C2", 100L, "MO100",
            CUSTOMER, STORE, "OFFLINE", "CASH", 100, "MXN", "SUCCESS", "R2", 100L));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "update mall_purchase_process set version=-1 where create_request_id='REQ-1'"));
    }

    @Test
    void mysqlIncrementAlsoExecutesInH2MysqlMode() throws Exception {
        String mysqlUrl = "jdbc:h2:mem:purchase_process_mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        try (Connection connection = new DriverManagerDataSource(mysqlUrl, "sa", "").getConnection()) {
            connection.createStatement().execute("drop all objects");
            connection.createStatement().execute("create table mall_order(order_id bigint primary key,status varchar(32))");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("", false)));
            try (var tables = connection.getMetaData().getTables(null, null, "mall_purchase_process", null)) {
                assertTrue(tables.next());
            }
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script("", true)));
            try (var tables = connection.getMetaData().getTables(null, null, "mall_purchase_process", null)) {
                assertFalse(tables.next());
            }
        }
    }

    private MallPurchaseProcessMapper processMapper() {
        return context.getBean(MallPurchaseProcessMapper.class);
    }

    private void mockStoreAndGoods(long storeId, long goodsId) {
        MallStore store = new MallStore();
        store.setStoreId(storeId);
        store.setStatus(EnableStatusEnum.ENABLE.getCode());
        store.setSupportPickup("1");
        when(storeMapper.selectById(storeId)).thenReturn(store);
        MallGoods goods = new MallGoods();
        goods.setGoodsId(goodsId);
        goods.setStatus(GoodsStatusEnum.ON_SHELF.getCode());
        when(goodsMapper.selectById(goodsId)).thenReturn(goods);
    }

    private long count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }

    private PurchaseProcessCreateBo createBo(String requestId) {
        PurchaseProcessCreateBo bo = new PurchaseProcessCreateBo();
        bo.setRequestId(requestId);
        bo.setEntryType("APPOINTMENT_VISIT");
        bo.setTargetStoreId(STORE);
        bo.setTargetGoodsId(GOODS);
        bo.setIntendedPayType("INSTALLMENT");
        return bo;
    }

    private StoreVisitVerifyBo verifyBo(String code, String requestId) {
        StoreVisitVerifyBo bo = new StoreVisitVerifyBo();
        bo.setPassCode(code);
        bo.setRequestId(requestId);
        return bo;
    }

    private Path script(String directory, boolean rollback) {
        Path current = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6; i++) {
            Path candidate = current.resolve("script/sql/legacy").resolve(directory)
                .resolve("ry-mall-online-offline-purchase" + (rollback ? "-rollback" : "") + ".sql");
            if (Files.exists(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("找不到线上线下流程迁移脚本");
    }

    @Configuration(proxyBeanMethods = false)
    @MapperScan("com.folypay.mall.purchase.mapper")
    static class TestConfig {

        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(URL, "sa", "");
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
        DataSourceTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }

        @Bean
        MallPurchaseProperties properties() {
            MallPurchaseProperties properties = new MallPurchaseProperties();
            properties.setEnabled(true);
            return properties;
        }

        @Bean
        MallStoreMapper storeMapper() {
            return Mockito.mock(MallStoreMapper.class);
        }

        @Bean
        MallGoodsMapper goodsMapper() {
            return Mockito.mock(MallGoodsMapper.class);
        }

        @Bean
        StoreAccessService accessService() {
            return Mockito.mock(StoreAccessService.class);
        }

        @Bean
        AppPurchaseProcessService appPurchaseProcessService(MallPurchaseProperties properties,
                                                            MallPurchaseProcessMapper processMapper,
                                                            MallVisitPassMapper passMapper,
                                                            MallPurchaseProcessEventMapper eventMapper,
                                                            MallStoreMapper storeMapper,
                                                            MallGoodsMapper goodsMapper) {
            return new AppPurchaseProcessService(properties, processMapper, passMapper, eventMapper,
                storeMapper, goodsMapper);
        }

        @Bean
        StoreVisitService storeVisitService(MallPurchaseProperties properties, StoreAccessService accessService,
                                            MallPurchaseProcessMapper processMapper, MallVisitPassMapper passMapper,
                                            MallStoreVisitMapper visitMapper,
                                            MallPurchaseProcessEventMapper eventMapper) {
            return new StoreVisitService(properties, accessService, processMapper, passMapper, visitMapper, eventMapper);
        }
    }
}
