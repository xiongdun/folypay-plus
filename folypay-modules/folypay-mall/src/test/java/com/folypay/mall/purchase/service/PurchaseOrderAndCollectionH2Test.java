package com.folypay.mall.purchase.service;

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
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.mall.purchase.domain.MallPurchaseOutbox;
import com.folypay.mall.purchase.mapper.MallPurchaseOutboxMapper;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.purchase.domain.bo.OfflineCollectionRegisterBo;
import com.folypay.mall.purchase.domain.bo.OfflineRefundRegisterBo;
import com.folypay.mall.purchase.domain.bo.DeliveryRegisterBo;
import com.folypay.mall.purchase.domain.bo.CollectionDecisionBo;
import com.folypay.mall.purchase.domain.bo.PurchaseOrderCreateBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCancelBo;
import com.folypay.mall.purchase.domain.bo.PurchaseProcessCreateBo;
import com.folypay.mall.purchase.domain.vo.CollectionVo;
import com.folypay.mall.purchase.domain.vo.PurchaseOrderCustomerVo;
import com.folypay.mall.purchase.domain.vo.PurchaseOrderVo;
import com.folypay.mall.purchase.domain.vo.PurchaseProcessVo;
import com.folypay.mall.purchase.domain.vo.RefundVo;
import com.folypay.mall.purchase.domain.vo.DeliveryVo;
import com.folypay.mall.purchase.domain.vo.PurchaseProgressVo;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import com.folypay.mall.service.impl.MallOrderServiceImpl;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

class PurchaseOrderAndCollectionH2Test {

    private static final String URL = "jdbc:h2:mem:purchase_order_collection;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
    private static final long CUSTOMER = 7L;
    private static final long EMPLOYEE = 55L;
    private static final long STORE = 301L;
    private static final long GOODS = 9001L;

    private AnnotationConfigApplicationContext context;
    private AppPurchaseProcessService processService;
    private PurchaseOrderService orderService;
    private PurchaseCollectionService collectionService;
    private PurchaseFulfillmentService fulfillmentService;
    private PurchaseCancellationService cancellationService;
    private PurchaseProcessLifecycleService lifecycleService;
    private PurchaseOutboxDispatcher outboxDispatcher;
    private MallCreditService creditService;
    private PurchaseProgressService progressService;
    private AppPurchaseQueryService queryService;
    private JsonMapper jsonMapper;
    private PurchaseOnlineCollectionService onlineCollectionService;
    private PurchaseOnlineRefundService onlineRefundService;
    private StoreAccessService accessService;
    private MallPurchaseProcessMapper processMapper;
    private MallOrderMapper orderMapper;
    private MallGoodsMapper goodsMapper;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() throws Exception {
        DataSource dataSource = new DriverManagerDataSource(URL, "sa", "");
        try (Connection connection = dataSource.getConnection()) {
            jdbc = new JdbcTemplate(dataSource);
            jdbc.execute("drop all objects");
            createTable(jdbc, MallOrder.class, "purchaseProcessId");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script()));
            createTable(jdbc, MallStore.class);
            createTable(jdbc, MallGoods.class);
            createTable(jdbc, MallOrderItem.class);
            createTable(jdbc, com.folypay.mall.store.domain.StoreEmployee.class);
            createTable(jdbc, com.folypay.mall.store.domain.StoreEmployeeStore.class);
        }
        context = new AnnotationConfigApplicationContext(TestConfig.class);
        jdbc = context.getBean(JdbcTemplate.class);
        processService = Mockito.spy((AppPurchaseProcessService) org.springframework.test.util.AopTestUtils.getTargetObject(context.getBean(AppPurchaseProcessService.class)));
        doReturn(CUSTOMER).when(processService).currentUserId();
        orderService = context.getBean(PurchaseOrderService.class);
        collectionService = Mockito.spy((PurchaseCollectionService) org.springframework.test.util.AopTestUtils.getTargetObject(context.getBean(PurchaseCollectionService.class)));
        doReturn(CUSTOMER).when(collectionService).currentUserId();
        fulfillmentService = Mockito.spy((PurchaseFulfillmentService) org.springframework.test.util.AopTestUtils.getTargetObject(context.getBean(PurchaseFulfillmentService.class)));
        doReturn(CUSTOMER).when(fulfillmentService).currentUserId();
        cancellationService = Mockito.spy((PurchaseCancellationService) org.springframework.test.util.AopTestUtils.getTargetObject(context.getBean(PurchaseCancellationService.class)));
        doReturn(CUSTOMER).when(cancellationService).currentUserId();
        lifecycleService = context.getBean(PurchaseProcessLifecycleService.class);
        outboxDispatcher = context.getBean(PurchaseOutboxDispatcher.class);
        creditService = context.getBean(MallCreditService.class);
        progressService = Mockito.spy((PurchaseProgressService) org.springframework.test.util.AopTestUtils.getTargetObject(context.getBean(PurchaseProgressService.class)));
        doReturn(CUSTOMER).when(progressService).currentUserId();
        queryService = Mockito.spy((AppPurchaseQueryService) org.springframework.test.util.AopTestUtils.getTargetObject(context.getBean(AppPurchaseQueryService.class)));
        doReturn(CUSTOMER).when(queryService).currentUserId();
        jsonMapper = context.getBean(JsonMapper.class);
        onlineCollectionService = Mockito.spy((PurchaseOnlineCollectionService) org.springframework.test.util.AopTestUtils.getTargetObject(context.getBean(PurchaseOnlineCollectionService.class)));
        doReturn(CUSTOMER).when(onlineCollectionService).currentUserId();
        onlineRefundService = context.getBean(PurchaseOnlineRefundService.class);
        accessService = context.getBean(StoreAccessService.class);
        when(accessService.require(Mockito.anyString()))
            .thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
        processMapper = context.getBean(MallPurchaseProcessMapper.class);
        orderMapper = context.getBean(MallOrderMapper.class);
        goodsMapper = context.getBean(MallGoodsMapper.class);
        seedStoreAndGoods();
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void staffCreatesInstallmentOrderForCustomerAndQueuesOneDraftCommand() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "INSTALLMENT"));

        assertTrue(order.getOrderNo().startsWith("MP"));
        assertEquals(CUSTOMER, order.getCustomerUserId());
        assertEquals(EMPLOYEE, order.getEmployeeId());
        assertEquals(process.getProcessId(), order.getPurchaseProcessId());
        assertEquals("PENDING_CREDIT", order.getStatus());
        assertEquals(0, new BigDecimal("2000.00").compareTo(order.getDownPayment()));
        assertEquals(0, new BigDecimal("10000.00").compareTo(order.getInstallmentAmount()));
        assertEquals(9, stock());
        assertEquals(1, count("mall_purchase_outbox where event_type='CREDIT_DRAFT_REQUESTED' and status='PENDING'"));
        assertEquals("IN_TRADE", processMapper.selectById(process.getProcessId()).getCurrentStage());
        assertNull(orderMapper.selectById(order.getOrderId()).getCreditApplyNo());

        PurchaseOrderVo replay = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "INSTALLMENT"));
        assertEquals(order.getOrderId(), replay.getOrderId());
        assertEquals(9, stock());
        assertEquals(1, count("mall_order"));
        assertEquals(1, count("mall_purchase_outbox"));
    }

    @Test
    void fullOrderOfflineCollectionNeedsBothPartiesAndRefundIsReversible() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        assertEquals("UNPAID", order.getStatus());
        assertEquals(0, count("mall_purchase_outbox"));

        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("COLLECT-1");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/cash-1");
        CollectionVo pending = collectionService.registerOffline(order.getOrderNo(), register);
        assertEquals("WAIT_CONFIRM", pending.getStatus());
        assertEquals(EMPLOYEE, pending.getRegisteredByEmployeeId());
        assertNull(pending.getConfirmedByCustomerId());

        CollectionVo replay = collectionService.registerOffline(order.getOrderNo(), register);
        assertEquals(pending.getCollectionId(), replay.getCollectionId());
        CollectionVo rejected = collectionService.decideCollection(order.getOrderNo(),
            pending.getCollectionId(), decision("CONFIRM-1", false, "金额有误"));
        assertEquals("FAILED", rejected.getStatus());
        CollectionVo retryPending = collectionService.registerOffline(order.getOrderNo(), register);
        assertEquals("FAILED", retryPending.getStatus());

        register.setRequestId("COLLECT-2");
        CollectionVo second = collectionService.registerOffline(order.getOrderNo(), register);
        CollectionVo success = collectionService.decideCollection(order.getOrderNo(), second.getCollectionId(),
            decision("CONFIRM-2", true, null));
        assertEquals("SUCCESS", success.getStatus());
        assertEquals(CUSTOMER, success.getConfirmedByCustomerId());
        CollectionVo confirmReplay = collectionService.decideCollection(order.getOrderNo(), second.getCollectionId(),
            decision("CONFIRM-2", true, null));
        assertEquals(success.getCollectionId(), confirmReplay.getCollectionId());
        assertEquals(1, count("mall_collection_order where status='SUCCESS'"));
        register.setRequestId("COLLECT-3");
        assertThrows(ServiceException.class, () -> collectionService.registerOffline(order.getOrderNo(), register));

        OfflineRefundRegisterBo refund = new OfflineRefundRegisterBo();
        refund.setRequestId("REFUND-1");
        refund.setChannel("CASH");
        refund.setAmount(new BigDecimal("12000.00"));
        refund.setCurrency("MXN");
        refund.setEvidenceRef("receipt://store/301/refund-1");
        RefundVo registered = collectionService.registerOfflineRefund(order.getOrderNo(), second.getCollectionId(),
            refund);
        assertEquals("REGISTERED", registered.getStatus());
        assertThrows(ServiceException.class, () -> collectionService.registerOfflineRefund(order.getOrderNo(),
            second.getCollectionId(), refund("REFUND-OVER", "1.00")));
        RefundVo done = collectionService.decideRefund(order.getOrderNo(), registered.getRefundId(),
            decision("REFUND-CONFIRM-1", true, null));
        assertEquals("SUCCESS", done.getStatus());
        assertEquals("SUCCESS", collectionService.decideRefund(order.getOrderNo(), registered.getRefundId(),
            decision("REFUND-CONFIRM-1", true, null)).getStatus());
        assertEquals(1, count("mall_collection_refund where status='SUCCESS'"));
    }

    @Test
    void wrongAmountAndWrongStoreCannotRegisterOrConfirm() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        OfflineCollectionRegisterBo bad = new OfflineCollectionRegisterBo();
        bad.setRequestId("BAD-1");
        bad.setChannel("CASH");
        bad.setAmount(new BigDecimal("11999.00"));
        bad.setCurrency("MXN");
        bad.setEvidenceRef("receipt");
        assertThrows(ServiceException.class, () -> collectionService.registerOffline(order.getOrderNo(), bad));
        bad.setAmount(new BigDecimal("12000.00"));
        when(accessService.require("store:collection:offline"))
            .thenReturn(new StoreSession(EMPLOYEE, 999L, Set.of("*")));
        assertThrows(ServiceException.class, () -> collectionService.registerOffline(order.getOrderNo(), bad));
        assertEquals(0, count("mall_collection_order"));

        when(accessService.require("store:collection:offline"))
            .thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
        bad.setRequestId("GOOD-1");
        CollectionVo pending = collectionService.registerOffline(order.getOrderNo(), bad);
        doReturn(CUSTOMER + 1).when(collectionService).currentUserId();
        assertThrows(ServiceException.class, () -> collectionService.decideCollection(order.getOrderNo(),
            pending.getCollectionId(), decision("OTHER-USER", true, null)));
        doReturn(CUSTOMER).when(collectionService).currentUserId();
        jdbc.update("update mall_collection_order set amount=11999 where collection_id=?", pending.getCollectionId());
        assertThrows(ServiceException.class, () -> collectionService.decideCollection(order.getOrderNo(),
            pending.getCollectionId(), decision("TAMPERED", true, null)));
        jdbc.update("update mall_collection_order set amount=12000,expires_at=? where collection_id=?",
            MallTime.now().minusSeconds(1), pending.getCollectionId());
        assertThrows(ServiceException.class, () -> collectionService.decideCollection(order.getOrderNo(),
            pending.getCollectionId(), decision("EXPIRED", true, null)));
        assertEquals(0, count("mall_collection_order where status='SUCCESS'"));
    }

    @Test
    void customerOrderQueryReturnsPickupCodeOnlyToOwner() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo created = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        String pickupCode = orderMapper.selectById(created.getOrderId()).getPickupCode();
        assertNotNull(pickupCode);
        assertEquals(PurchaseOrderVo.class, created.getClass());
        assertFalse(jsonMapper.writeValueAsString(created).contains("pickupCode"));

        List<PurchaseOrderCustomerVo> mine = queryService.orders(process.getProcessNo());
        assertEquals(1, mine.size());
        assertEquals(created.getOrderNo(), mine.getFirst().getOrderNo());
        assertEquals(pickupCode, mine.getFirst().getPickupCode());

        doReturn(CUSTOMER + 1).when(queryService).currentUserId();
        assertThrows(ServiceException.class, () -> queryService.orders(process.getProcessNo()));
        doReturn(CUSTOMER).when(queryService).currentUserId();
    }

    @Test
    void storeWorkbenchSummaryAndTimelineReflectRealPurchaseFacts() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-WORKBENCH", "FULL"));
        var storeOrders = new com.folypay.mall.store.service.StoreOrderService(accessService, null, orderMapper,
            processMapper, context.getBean(MallOrderItemMapper.class), context.getBean(MallCollectionOrderMapper.class),
            context.getBean(com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper.class),
            context.getBean(MallOrderServiceImpl.class), null,
            Mockito.mock(com.folypay.mall.store.service.StoreAuditService.class),
            new com.folypay.mall.store.service.StoreWorkbenchProperties(), List.of());
        var summary = storeOrders.getOrder(order.getOrderNo());
        assertEquals(process.getProcessNo(), summary.getProcessNo());
        assertEquals(order.getPurchaseProcessId(), summary.getPurchaseProcessId());
        assertEquals("FULL", summary.getPayType());
        assertEquals("手机", summary.getGoodsNameZh());
        assertEquals("Teléfono", summary.getGoodsNameEs());
        assertEquals("Phone", summary.getGoodsNameEn());
        assertEquals(1, summary.getGoodsQuantity());
        assertFalse(jsonMapper.writeValueAsString(summary).contains("pickupCode"));

        var created = storeOrders.timeline(order.getOrderNo());
        assertEquals("PENDING_PAYMENT", created.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PENDING_PAYMENT"),
            created.getEntries().stream().map(com.folypay.mall.store.service.StoreWorkbenchModels.TimelineEntry::getCode).toList());

        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("COLLECT-WORKBENCH");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/workbench-cash");
        CollectionVo pendingCollection = collectionService.registerOffline(order.getOrderNo(), register);
        var collectionPending = storeOrders.timeline(order.getOrderNo());
        assertEquals("COLLECTION_PENDING", collectionPending.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "COLLECTION_PENDING"),
            collectionPending.getEntries().stream().map(com.folypay.mall.store.service.StoreWorkbenchModels.TimelineEntry::getCode).toList());

        collectionService.decideCollection(order.getOrderNo(), pendingCollection.getCollectionId(),
            decision("CONFIRM-WORKBENCH", true, null));
        var paid = storeOrders.timeline(order.getOrderNo());
        assertEquals("PAID", paid.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PAID"),
            paid.getEntries().stream().map(com.folypay.mall.store.service.StoreWorkbenchModels.TimelineEntry::getCode).toList());

        String pickupCode = orderMapper.selectById(order.getOrderId()).getPickupCode();
        DeliveryVo registered = fulfillmentService.register(order.getOrderNo(),
            deliveryBo(pickupCode, "DELIVERY-WORKBENCH"));
        var deliveryPending = storeOrders.timeline(order.getOrderNo());
        assertEquals("DELIVERY_PENDING", deliveryPending.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PAID", "DELIVERY_PENDING"),
            deliveryPending.getEntries().stream().map(com.folypay.mall.store.service.StoreWorkbenchModels.TimelineEntry::getCode).toList());

        fulfillmentService.decide(order.getOrderNo(), registered.getDeliveryId(),
            decision("CONFIRM-DELIVERY-WORKBENCH", true, null));
        var completed = storeOrders.timeline(order.getOrderNo());
        assertEquals("COMPLETED", completed.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PAID", "DELIVERY_CONFIRMED", "COMPLETED"),
            completed.getEntries().stream().map(com.folypay.mall.store.service.StoreWorkbenchModels.TimelineEntry::getCode).toList());

        when(accessService.require("store:order:list"))
            .thenReturn(new StoreSession(EMPLOYEE, 999L, Set.of("*")));
        assertThrows(ServiceException.class, () -> storeOrders.timeline(order.getOrderNo()));
        when(accessService.require("store:order:list"))
            .thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
    }

    @Test
    void fullDeliveryWaitsForPaymentAndBothConfirmationsThenWins() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        MallOrderServiceImpl orderDomain = context.getBean(MallOrderServiceImpl.class);
        assertThrows(ServiceException.class, () -> orderDomain.complete(order.getOrderId()));
        assertThrows(ServiceException.class, () -> orderDomain.deliver(order.getOrderId()));
        String pickupCode = orderMapper.selectById(order.getOrderId()).getPickupCode();
        DeliveryRegisterBo delivery = deliveryBo(pickupCode, "DELIVERY-1");
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(), delivery));

        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("COLLECT-1");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/cash-1");
        CollectionVo pending = collectionService.registerOffline(order.getOrderNo(), register);
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(), delivery));
        collectionService.decideCollection(order.getOrderNo(), pending.getCollectionId(),
            decision("CONFIRM-1", true, null));

        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(),
            deliveryBo("WRONG-PICKUP", "DELIVERY-WRONG-PICKUP")));
        DeliveryRegisterBo noIdentifier = deliveryBo(pickupCode, "DELIVERY-NO-IDENTIFIER");
        noIdentifier.setItemIdentifiers(List.of());
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(), noIdentifier));
        assertEquals(0, count("mall_order_delivery"));

        DeliveryVo registered = fulfillmentService.register(order.getOrderNo(), delivery);
        assertEquals("WAIT_CUSTOMER_CONFIRM", registered.getStatus());
        assertEquals("STANDARD", registered.getProfileType());
        assertEquals(1, registered.getItemIdentifiers().size());
        assertEquals("IN_TRADE", processMapper.selectById(process.getProcessId()).getCurrentStage());
        assertEquals("UNPAID", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals(0, count("mall_purchase_outbox where event_type='LOAN_REQUESTED'"));

        DeliveryVo confirmed = fulfillmentService.decide(order.getOrderNo(), registered.getDeliveryId(),
            decision("DELIVERY-CONFIRM-1", true, null));
        assertEquals("CONFIRMED", confirmed.getStatus());
        assertEquals(CUSTOMER, confirmed.getCustomerConfirmedBy());
        assertEquals("COMPLETED", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals("WON", processMapper.selectById(process.getProcessId()).getLifecycleStatus());
        assertEquals("WON", processMapper.selectById(process.getProcessId()).getLifecycleStatus());
        assertEquals(registered.getDeliveryId(), fulfillmentService.decide(order.getOrderNo(),
            registered.getDeliveryId(), decision("DELIVERY-CONFIRM-1", true, null)).getDeliveryId());
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(),
            deliveryBo(pickupCode, "DELIVERY-2")));
    }

    @Test
    void cancellationRequiresRefundAndRestoresStockOnlyOnceThenClose() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("COLLECT-1");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/cash-1");
        CollectionVo pending = collectionService.registerOffline(order.getOrderNo(), register);
        CollectionVo paid = collectionService.decideCollection(order.getOrderNo(), pending.getCollectionId(),
            decision("CONFIRM-1", true, null));
        PurchaseCancelBo cancel = new PurchaseCancelBo();
        cancel.setRequestId("CANCEL-1");
        cancel.setReason("客户不再购买");

        assertThrows(ServiceException.class, () -> cancellationService.cancelAttempt(process.getProcessNo(),
            order.getOrderNo(), cancel));
        assertEquals("UNPAID", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals(9, stock());

        OfflineRefundRegisterBo refund = refund("REFUND-1", "12000.00");
        RefundVo refunded = collectionService.registerOfflineRefund(order.getOrderNo(), paid.getCollectionId(), refund);
        assertThrows(ServiceException.class, () -> cancellationService.cancelAttempt(process.getProcessNo(),
            order.getOrderNo(), cancel));
        collectionService.decideRefund(order.getOrderNo(), refunded.getRefundId(), decision("RF-CONFIRM", true, null));

        PurchaseProcessVo cancelled = cancellationService.cancelAttempt(process.getProcessNo(), order.getOrderNo(), cancel);
        assertEquals("AT_STORE", cancelled.getCurrentStage());
        assertEquals("AT_STORE", cancellationService.cancelAttempt(process.getProcessNo(),
            order.getOrderNo(), cancel).getCurrentStage());
        assertEquals("CANCELLED", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals(10, stock());
        PurchaseCancelBo close = new PurchaseCancelBo();
        close.setRequestId("CLOSE-1");
        close.setReason("未成交");
        assertEquals("CLOSED", cancellationService.close(process.getProcessNo(), close).getLifecycleStatus());
        lifecycleService.recompute(order.getOrderId(), "LATE_CREDIT_RESULT", "late-credit-after-close");
        assertEquals("CLOSED", processMapper.selectById(process.getProcessId()).getLifecycleStatus());
        assertEquals("CANCELLED", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals(10, stock());
        assertEquals("CLOSED", cancellationService.close(process.getProcessNo(), close).getLifecycleStatus());
    }

    @Test
    void rejectedInstallmentCanCloseAttemptAndSwitchToFullInSameFlow() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo installment = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "INSTALLMENT"));
        jdbc.update("update mall_order set status='CREDIT_REJECTED' where order_id=?", installment.getOrderId());
        PurchaseCancelBo cancel = new PurchaseCancelBo();
        cancel.setRequestId("CANCEL-1");
        cancel.setReason("授信拒绝后改全款");
        PurchaseProcessVo available = cancellationService.cancelAttempt(process.getProcessNo(),
            installment.getOrderNo(), cancel);
        assertEquals("IN_TRADE", available.getCurrentStage());
        assertEquals(10, stock());
        jdbc.update("update mall_order set credit_cancel_status='SUCCESS' where order_id=?", installment.getOrderId());
        lifecycleService.resumeAfterClosedAttempt(installment.getOrderId());
        assertEquals("AT_STORE", processMapper.selectById(process.getProcessId()).getCurrentStage());
        assertThrows(ServiceException.class, () -> orderService.create(process.getProcessNo(),
            orderBo("ORDER-1", "FULL")));

        PurchaseOrderVo full = orderService.create(process.getProcessNo(), orderBo("ORDER-2", "FULL"));
        assertEquals("FULL", full.getPayType());
        assertEquals(CUSTOMER, full.getCustomerUserId());
        assertEquals(installment.getPurchaseProcessId(), full.getPurchaseProcessId());
        assertEquals(9, stock());
        assertEquals(2, count("mall_order where purchase_process_id=" + process.getProcessId()));
        assertEquals("CANCELLED", orderMapper.selectById(installment.getOrderId()).getStatus());
    }

    @Test
    void creditDraftOutboxRetainsOrderOnFailureAndDeliversSameCommandOnce() {
        PurchaseProcessVo process = arrivedProcess();
        when(creditService.createCreditDraft(Mockito.any(RemoteCreditDraftCreateBo.class)))
            .thenThrow(new ServiceException("credit暂不可用"));
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "INSTALLMENT"));
        assertEquals(1, count("mall_purchase_outbox where status='PENDING'"));
        Long outboxId = context.getBean(MallPurchaseOutboxMapper.class).lambda()
            .eq(MallPurchaseOutbox::getAggregateId, order.getOrderId()).one().getOutboxId();
        MallPurchaseOutbox retry = context.getBean(MallPurchaseOutboxMapper.class).selectById(outboxId);
        assertEquals("PENDING", retry.getStatus());
        assertEquals(1, retry.getAttemptCount());
        assertNull(orderMapper.selectById(order.getOrderId()).getCreditApplyNo());
        assertEquals(1, count("mall_order"));
        assertEquals(9, stock());

        RemoteCreditVersionVo accepted = new RemoteCreditVersionVo();
        accepted.setApplyNo("CA-NEW");
        accepted.setMallOrderNo(order.getOrderNo());
        accepted.setCustomerUserId(CUSTOMER);
        accepted.setVersion(1);
        accepted.setStatus("DRAFT");
        when(creditService.createCreditDraft(Mockito.any(RemoteCreditDraftCreateBo.class))).thenReturn(accepted);
        outboxDispatcher.dispatchOne(outboxId);
        assertEquals("CA-NEW", orderMapper.selectById(order.getOrderId()).getCreditApplyNo());
        assertEquals(1, count("mall_purchase_outbox where status='SUCCESS'"));
        outboxDispatcher.dispatchOne(outboxId);
        Mockito.verify(creditService, Mockito.times(2)).createCreditDraft(Mockito.any(RemoteCreditDraftCreateBo.class));
    }

    @Test
    void creditDraftRecoveryRetriesDuePendingCommandForOpenOrder() {
        PurchaseProcessVo process = arrivedProcess();
        when(creditService.createCreditDraft(Mockito.any(RemoteCreditDraftCreateBo.class)))
            .thenThrow(new ServiceException("credit暂不可用"));
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "INSTALLMENT"));
        Long outboxId = context.getBean(MallPurchaseOutboxMapper.class).lambda()
            .eq(MallPurchaseOutbox::getAggregateId, order.getOrderId()).one().getOutboxId();
        assertFalse(outboxDispatcher.recoverCreditDraft(order.getOrderId()));

        jdbc.update("update mall_purchase_outbox set next_retry_time = ? where outbox_id = ?",
            LocalDateTime.of(2000, 1, 1, 0, 0), outboxId);
        RemoteCreditVersionVo accepted = new RemoteCreditVersionVo();
        accepted.setApplyNo("CA-RECOVERED");
        accepted.setMallOrderNo(order.getOrderNo());
        accepted.setCustomerUserId(CUSTOMER);
        accepted.setVersion(1);
        accepted.setStatus("DRAFT");
        when(creditService.createCreditDraft(Mockito.any(RemoteCreditDraftCreateBo.class))).thenReturn(accepted);

        assertTrue(outboxDispatcher.recoverCreditDraft(order.getOrderId()));
        assertEquals("CA-RECOVERED", orderMapper.selectById(order.getOrderId()).getCreditApplyNo());
        assertEquals(1, count("mall_purchase_outbox where status='SUCCESS'"));
        assertEquals(0, count("mall_purchase_outbox where status='DEAD'"));
    }

    @Test
    void creditDraftRecoveryResetsDeadCommandForManualRefresh() {
        PurchaseProcessVo process = arrivedProcess();
        when(creditService.createCreditDraft(Mockito.any(RemoteCreditDraftCreateBo.class)))
            .thenThrow(new ServiceException("credit暂不可用"));
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "INSTALLMENT"));
        Long outboxId = context.getBean(MallPurchaseOutboxMapper.class).lambda()
            .eq(MallPurchaseOutbox::getAggregateId, order.getOrderId()).one().getOutboxId();
        jdbc.update("update mall_purchase_outbox set status='DEAD', attempt_count=20 where outbox_id = ?", outboxId);
        RemoteCreditVersionVo accepted = new RemoteCreditVersionVo();
        accepted.setApplyNo("CA-DEAD-RECOVERED");
        accepted.setMallOrderNo(order.getOrderNo());
        accepted.setCustomerUserId(CUSTOMER);
        accepted.setVersion(1);
        accepted.setStatus("DRAFT");
        when(creditService.createCreditDraft(Mockito.any(RemoteCreditDraftCreateBo.class))).thenReturn(accepted);

        assertTrue(outboxDispatcher.recoverCreditDraft(order.getOrderId()));
        assertEquals("CA-DEAD-RECOVERED", orderMapper.selectById(order.getOrderId()).getCreditApplyNo());
        assertEquals(1, count("mall_purchase_outbox where status='SUCCESS'"));
    }

    @Test
    void installmentOrderCreationDoesNotRequireLocalProductConfiguration() {
        PurchaseProcessVo process = arrivedProcess();
        when(creditService.createCreditDraft(Mockito.any(RemoteCreditDraftCreateBo.class)))
            .thenThrow(new ServiceException("未找到可用的消费分期授信产品"));

        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "INSTALLMENT"));

        assertEquals("PENDING_CREDIT", order.getStatus());
        assertEquals(1, count("mall_purchase_outbox where event_type='CREDIT_DRAFT_REQUESTED' and status='PENDING'"));
        ArgumentCaptor<RemoteCreditDraftCreateBo> captor = ArgumentCaptor.forClass(RemoteCreditDraftCreateBo.class);
        Mockito.verify(creditService).createCreditDraft(captor.capture());
        assertNull(captor.getValue().getApplication().getApplyInfo().getProductId());
    }

    @Test
    void unifiedProgressFollowsFactsAndReturnsNextCustomerAction() {
        PurchaseProcessCreateBo create = new PurchaseProcessCreateBo();
        create.setRequestId("PROCESS-PROGRESS");
        create.setEntryType("BUY_IN_STORE");
        create.setTargetStoreId(STORE);
        create.setTargetGoodsId(GOODS);
        PurchaseProcessVo initial = processService.create(create);
        assertEquals("GENERATE_VISIT_PASS", progressService.progress(initial.getProcessNo()).getNextAction());
        assertTrue(progressService.progress(initial.getProcessNo()).getAllowedActions().contains("CHANGE_TARGET"));
        assertThrows(ServiceException.class, () -> orderService.create(initial.getProcessNo(), orderBo("EARLY", "FULL")));

        ProcessFixture fixture = arrivedFixture(initial);
        assertEquals("WAIT_STAFF_ORDER", progressService.progress(fixture.process.getProcessNo()).getNextAction());
        PurchaseOrderVo order = orderService.create(fixture.process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        PurchaseProgressVo unpaid = progressService.progress(fixture.process.getProcessNo());
        assertEquals("WAIT_STAFF_OR_PAY_ONLINE", unpaid.getNextAction());
        assertTrue(unpaid.getAllowedActions().contains("PAY_ONLINE"));

        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("COLLECT-1");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/cash-1");
        CollectionVo pending = collectionService.registerOffline(order.getOrderNo(), register);
        PurchaseProgressVo confirm = progressService.progress(fixture.process.getProcessNo());
        assertEquals("CONFIRM_COLLECTION", confirm.getNextAction());
        assertEquals(pending.getCollectionId(), confirm.getPendingCollectionId());
        collectionService.decideCollection(order.getOrderNo(), pending.getCollectionId(),
            decision("CONFIRM-1", true, null));
        assertEquals("WAIT_STAFF_DELIVERY", progressService.progress(fixture.process.getProcessNo()).getNextAction());

        String pickupCode = orderMapper.selectById(order.getOrderId()).getPickupCode();
        DeliveryVo registered = fulfillmentService.register(order.getOrderNo(), deliveryBo(pickupCode, "DELIVERY-1"));
        PurchaseProgressVo delivery = progressService.progress(fixture.process.getProcessNo());
        assertEquals("CONFIRM_DELIVERY", delivery.getNextAction());
        assertEquals(registered.getDeliveryId(), delivery.getPendingDeliveryId());
        fulfillmentService.decide(order.getOrderNo(), registered.getDeliveryId(),
            decision("DELIVERY-CONFIRM-1", true, null));
        PurchaseProgressVo done = progressService.progress(fixture.process.getProcessNo());
        assertEquals("COMPLETED", done.getNextAction());
        assertEquals("WON", done.getLifecycleStatus());
        assertTrue(done.getAllowedActions().isEmpty());
        PurchaseCancelBo cancelWon = new PurchaseCancelBo();
        cancelWon.setRequestId("CANCEL-WON");
        assertThrows(ServiceException.class, () -> cancellationService.cancelAttempt(fixture.process.getProcessNo(),
            order.getOrderNo(), cancelWon));
    }

    @Test
    void exceptionRemainsActiveAndDuplicateExceptionEventIsIdempotent() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        lifecycleService.markException(order.getOrderId(), "TEST_EXCEPTION", "TEST", "1");
        lifecycleService.markException(order.getOrderId(), "TEST_EXCEPTION", "TEST", "1");
        var stored = processMapper.selectById(process.getProcessId());
        assertEquals("ACTIVE", stored.getLifecycleStatus());
        assertEquals("EXCEPTION", stored.getCurrentStage());
        assertEquals("TEST_EXCEPTION", stored.getExceptionCode());
        assertEquals(1, count("mall_purchase_process_event where process_id=" + process.getProcessId()
            + " and event_type='PROCESS_EXCEPTION'"));
        PurchaseCancelBo close = new PurchaseCancelBo();
        close.setRequestId("CLOSE-1");
        close.setReason("测试");
        assertThrows(ServiceException.class, () -> cancellationService.close(process.getProcessNo(), close));
    }

    @Test
    void assistedFullOrderOnlinePaymentIsOwnerScopedAndRecoversUnknown() {
        MallOrder assisted = seedAssistedFullOrder(7001L, "MS-ASSISTED-ONLINE-1", CUSTOMER);
        var create = new com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo();
        create.setRequestId("ASSISTED-ONLINE-1");
        create.setChannel("CARD");
        CollectionVo attempt = onlineCollectionService.create(assisted.getOrderNo(), create);
        assertEquals("WAIT_PAY", attempt.getStatus());
        assertEquals("MALL_MOCK", attempt.getProvider());
        CollectionVo success = onlineCollectionService.mockSuccess(assisted.getOrderNo(), attempt.getCollectionId());
        assertEquals("SUCCESS", success.getStatus());
        assertEquals(1, count("mall_collection_order where order_no='MS-ASSISTED-ONLINE-1' and status='SUCCESS'"));

        doReturn(CUSTOMER + 1).when(onlineCollectionService).currentUserId();
        create.setRequestId("ASSISTED-ONLINE-2");
        assertThrows(ServiceException.class, () -> onlineCollectionService.create(assisted.getOrderNo(), create));
        doReturn(CUSTOMER).when(onlineCollectionService).currentUserId();

        MallOrder unclaimed = seedAssistedFullOrder(7002L, "MS-ASSISTED-ONLINE-2", null);
        create.setRequestId("ASSISTED-ONLINE-3");
        assertThrows(ServiceException.class, () -> onlineCollectionService.create(unclaimed.getOrderNo(), create));
        assertEquals(1, count("mall_collection_order"));
    }

    @Test
    void storeRegistersOfflineCollectionForAssistedFullOrderAndCancelGateHolds() {
        MallOrder assisted = seedAssistedFullOrder(7003L, "MS-ASSISTED-OFFLINE-1", CUSTOMER);
        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("ASSISTED-OFFLINE-1");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/assisted-cash");
        when(accessService.require("store:collection:offline"))
            .thenReturn(new StoreSession(EMPLOYEE, 999L, Set.of("*")));
        assertThrows(ServiceException.class, () -> collectionService.registerOffline(assisted.getOrderNo(), register));
        when(accessService.require("store:collection:offline"))
            .thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
        CollectionVo pending = collectionService.registerOffline(assisted.getOrderNo(), register);
        assertEquals("WAIT_CONFIRM", pending.getStatus());

        try (org.mockito.MockedStatic<com.folypay.common.satoken.utils.LoginHelper> login =
                 org.mockito.Mockito.mockStatic(com.folypay.common.satoken.utils.LoginHelper.class)) {
            login.when(com.folypay.common.satoken.utils.LoginHelper::getUserId).thenReturn(CUSTOMER);
            assertThrows(ServiceException.class, () -> context.getBean(MallOrderServiceImpl.class).cancelByCustomer(7003L));
        }
        assertEquals("UNPAID", orderMapper.selectById(7003L).getStatus());

        recordSuccess(assisted, pending, "ASSISTED-CONFIRM-1");
        try (org.mockito.MockedStatic<com.folypay.common.satoken.utils.LoginHelper> login =
                 org.mockito.Mockito.mockStatic(com.folypay.common.satoken.utils.LoginHelper.class)) {
            login.when(com.folypay.common.satoken.utils.LoginHelper::getUserId).thenReturn(CUSTOMER);
            assertThrows(ServiceException.class, () -> context.getBean(MallOrderServiceImpl.class).cancelByCustomer(7003L));
        }
        assertEquals("UNPAID", orderMapper.selectById(7003L).getStatus());

        MallOrder plain = seedAssistedFullOrder(7004L, "MS-ASSISTED-PLAIN-1", CUSTOMER);
        try (org.mockito.MockedStatic<com.folypay.common.satoken.utils.LoginHelper> login =
                 org.mockito.Mockito.mockStatic(com.folypay.common.satoken.utils.LoginHelper.class)) {
            login.when(com.folypay.common.satoken.utils.LoginHelper::getUserId).thenReturn(CUSTOMER);
            assertTrue(context.getBean(MallOrderServiceImpl.class).cancelByCustomer(plain.getOrderId()));
        }
        assertEquals("CANCELLED", orderMapper.selectById(plain.getOrderId()).getStatus());
    }

    private MallOrder seedAssistedFullOrder(Long orderId, String orderNo, Long userId) {
        MallOrder order = new MallOrder();
        order.setOrderId(orderId);
        order.setOrderNo(orderNo);
        order.setPickupCode("654321");
        order.setUserId(userId);
        order.setStoreId(STORE);
        order.setStoreNameEs("Sucursal Centro");
        order.setStoreNameZh("中心店");
        order.setStoreNameEn("Center");
        order.setContactName("Ana");
        order.setContactPhone("+525512345678");
        order.setTotalAmount(new BigDecimal("12000.00"));
        order.setIvaRate(new BigDecimal("16.00"));
        order.setIvaAmount(new BigDecimal("1655.17"));
        order.setSubtotalAmount(new BigDecimal("10344.83"));
        order.setCurrency("MXN");
        order.setInvoiceRequired("0");
        order.setPayType("FULL");
        order.setStatus("UNPAID");
        order.setSource("STORE_ASSISTED");
        order.setCollectionSource("OFFLINE");
        order.setClaimStatus("CLAIMED");
        order.setDelFlag("0");
        order.setCreateTime(MallTime.now());
        orderMapper.insert(order);
        return order;
    }

    private void recordSuccess(MallOrder order, CollectionVo pending, String requestId) {
        CollectionVo success = collectionService.decideCollection(order.getOrderNo(), pending.getCollectionId(),
            decision(requestId, true, null));
        assertEquals("SUCCESS", success.getStatus());
    }

    @Test
    void storeReadsOwnOrderCollectionsAndRejectsOtherStore() {
        MallOrder assisted = seedAssistedFullOrder(7005L, "MS-ASSISTED-STORE-READ", CUSTOMER);
        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("STORE-READ-OFFLINE-1");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/read");
        when(accessService.require("store:collection:offline"))
            .thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
        CollectionVo pending = collectionService.registerOffline(assisted.getOrderNo(), register);
        collectionService.decideCollection(assisted.getOrderNo(), pending.getCollectionId(),
            decision("STORE-READ-CONFIRM", true, null));
        var online = new com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo();
        online.setRequestId("STORE-READ-ONLINE-1");
        online.setChannel("CARD");
        MallOrder onlineOrder = seedAssistedFullOrder(7006L, "MS-ASSISTED-STORE-ONLINE", CUSTOMER);
        CollectionVo onlineAttempt = onlineCollectionService.create(onlineOrder.getOrderNo(), online);
        onlineCollectionService.mockSuccess(onlineOrder.getOrderNo(), onlineAttempt.getCollectionId());

        when(accessService.require("store:order:list"))
            .thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
        List<CollectionVo> offlineRows = collectionService.listForStore(assisted.getOrderNo());
        assertEquals(1, offlineRows.size());
        assertEquals("OFFLINE", offlineRows.getFirst().getSourceType());
        assertEquals("SUCCESS", offlineRows.getFirst().getStatus());
        List<CollectionVo> onlineRows = collectionService.listForStore(onlineOrder.getOrderNo());
        assertEquals(1, onlineRows.size());
        assertEquals("ONLINE", onlineRows.getFirst().getSourceType());
        assertEquals("SUCCESS", onlineRows.getFirst().getStatus());
        assertNotNull(onlineRows.getFirst().getPaidAt());

        when(accessService.require("store:order:list"))
            .thenReturn(new StoreSession(EMPLOYEE, 999L, Set.of("*")));
        assertThrows(ServiceException.class, () -> collectionService.listForStore(assisted.getOrderNo()));
    }

    @Test
    void mockOnlinePaymentUsesSameSuccessConstraintWithoutCreditPayment() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        var create = new com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo();
        create.setRequestId("ONLINE-1");
        create.setChannel("CARD");
        CollectionVo attempt = onlineCollectionService.create(order.getOrderNo(), create);
        assertEquals("WAIT_PAY", attempt.getStatus());
        assertEquals("MALL_MOCK", attempt.getProvider());
        assertEquals("MALL_MOCK", collectionService.listMine(order.getOrderNo()).stream()
            .filter(item -> item.getCollectionId().equals(attempt.getCollectionId()))
            .findFirst().orElseThrow().getProvider());
        CollectionVo success = onlineCollectionService.mockSuccess(order.getOrderNo(), attempt.getCollectionId());
        assertEquals("SUCCESS", success.getStatus());
        assertEquals("SUCCESS", onlineCollectionService.mockSuccess(order.getOrderNo(), attempt.getCollectionId()).getStatus());
        assertEquals(1, count("mall_collection_order where status='SUCCESS'"));
        assertEquals(0, count("mall_purchase_outbox"));
        create.setRequestId("ONLINE-2");
        assertThrows(ServiceException.class, () -> onlineCollectionService.create(order.getOrderNo(), create));

        long duplicateId = 990000001L;
        jdbc.execute("create table tmp_duplicate_collection as select * from mall_collection_order where collection_id="
            + attempt.getCollectionId());
        jdbc.update("update tmp_duplicate_collection set collection_id=?, collection_no='CO-DUP',"
            + " request_id='DUP-SUCCESS', status='WAIT_PAY', success_lock=null, channel_trade_no=null, paid_at=null",
            duplicateId);
        jdbc.execute("insert into mall_collection_order select * from tmp_duplicate_collection");
        jdbc.execute("drop table tmp_duplicate_collection");
        onlineCollectionService.applyResult(duplicateId,
            new com.folypay.mall.purchase.gateway.MallCollectionGateway.Result("SUCCESS", "MOCK-DUP",
                true, order.getTotalAmount(), "MXN", order.getTotalAmount(), MallTime.now(), null));
        assertEquals(1, count("mall_collection_order where status='SUCCESS'"));
        var duplicated = context.getBean(MallCollectionOrderMapper.class).selectById(duplicateId);
        assertEquals("FAILED", duplicated.getStatus());
        assertEquals("DUPLICATE_SUCCESS_ATTEMPT", duplicated.getFailureCode());
        assertEquals("EXCEPTION", processMapper.selectById(process.getProcessId()).getCurrentStage());
        assertEquals("ACTIVE", processMapper.selectById(process.getProcessId()).getLifecycleStatus());
        assertEquals(0, count("mall_purchase_outbox"));
    }

    @Test
    void onlineRefundIsFinalOnlyOnceAndRejectedOfflineCanSwitchToMockOnline() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        OfflineCollectionRegisterBo offline = new OfflineCollectionRegisterBo();
        offline.setRequestId("OFFLINE-1");
        offline.setChannel("CASH");
        offline.setAmount(new BigDecimal("12000.00"));
        offline.setCurrency("MXN");
        offline.setEvidenceRef("receipt://store/301/cash-1");
        CollectionVo offlineAttempt = collectionService.registerOffline(order.getOrderNo(), offline);
        collectionService.decideCollection(order.getOrderNo(), offlineAttempt.getCollectionId(),
            decision("REJECT-OFFLINE", false, "改为线上"));
        var online = new com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo();
        online.setRequestId("ONLINE-1");
        online.setChannel("CARD");
        CollectionVo paid = onlineCollectionService.create(order.getOrderNo(), online);
        onlineCollectionService.mockSuccess(order.getOrderNo(), paid.getCollectionId());
        when(accessService.require("store:collection:refund"))
            .thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
        OfflineRefundRegisterBo request = refund("ONLINE-REFUND-1", "12000.00");
        request.setChannel("CARD");
        RefundVo refunded = onlineRefundService.register(order.getOrderNo(), paid.getCollectionId(), request);
        assertEquals("SUCCESS", refunded.getStatus());
        assertEquals("ONLINE", refunded.getSourceType());
        assertEquals("SUCCESS", onlineRefundService.register(order.getOrderNo(), paid.getCollectionId(), request).getStatus());
        onlineRefundService.applyResult(refunded.getRefundId(), new com.folypay.mall.purchase.gateway.MallCollectionGateway.Result(
            "SUCCESS", "MOCK-REFUND-DUPLICATE", true, new BigDecimal("12000.00"), "MXN",
            new BigDecimal("12000.00"), MallTime.now(), null));
        assertEquals(1, count("mall_collection_refund where status='SUCCESS'"));
        assertEquals(1, count("mall_collection_order where status='SUCCESS'"));
        assertEquals("SUCCESS", context.getBean(MallCollectionOrderMapper.class).selectById(paid.getCollectionId()).getStatus());
        request.setRequestId("ONLINE-REFUND-2");
        assertThrows(ServiceException.class,
            () -> onlineRefundService.register(order.getOrderNo(), paid.getCollectionId(), request));
    }

    @Test
    void fulfillmentProfileVersionsCannotEnableIncompleteRules() {
        var mapper = context.getBean(com.folypay.mall.purchase.mapper.MallFulfillmentProfileMapper.class);
        var admin = new FulfillmentProfileAdminService(mapper, fulfillmentService);
        var incomplete = new com.folypay.mall.purchase.domain.MallFulfillmentProfile();
        incomplete.setProfileCode("PHONE");
        incomplete.setProfileType("STANDARD");
        incomplete.setScopeType("GOODS");
        incomplete.setScopeId(GOODS);
        incomplete.setRequirementsJson("[\"PICKUP_CODE\"]");
        var v1 = admin.createVersion(incomplete);
        assertEquals(1, v1.getVersion());
        assertEquals("DISABLE", v1.getStatus());
        assertThrows(ServiceException.class, () -> admin.enable(v1.getProfileId()));
        assertEquals("DISABLE", mapper.selectById(v1.getProfileId()).getStatus());

        incomplete.setRequirementsJson("[\"PICKUP_CODE\",\"RECIPIENT\",\"ITEM_IDENTIFIER\",\"CUSTOMER_ACCEPTANCE\"]");
        var v2 = admin.createVersion(incomplete);
        assertEquals(2, v2.getVersion());
        assertEquals("ENABLE", admin.enable(v2.getProfileId()).getStatus());
        assertEquals("DISABLE", admin.disable(v2.getProfileId()).getStatus());
    }

    @Test
    void failedOnlineRefundIsFinalAuditFactAndCanBeRetriedWithNewRequest() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-REFUND-FAIL", "FULL"));
        var create = new com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo();
        create.setRequestId("ONLINE-REFUND-FAIL");
        create.setChannel("CARD");
        CollectionVo paid = onlineCollectionService.create(order.getOrderNo(), create);
        onlineCollectionService.mockSuccess(order.getOrderNo(), paid.getCollectionId());
        var gateway = Mockito.mock(com.folypay.mall.purchase.gateway.MallCollectionGateway.class);
        when(gateway.providerCode()).thenReturn(com.folypay.mall.purchase.gateway.MockMallCollectionGateway.PROVIDER);
        when(gateway.refund(Mockito.any())).thenReturn(new com.folypay.mall.purchase.gateway.MallCollectionGateway.Result(
            "FAILED", null, true, new BigDecimal("12000.00"), "MXN", null, MallTime.now(), "渠道拒绝退款"));
        var service = new PurchaseOnlineRefundService(orderMapper, context.getBean(MallCollectionOrderMapper.class),
            context.getBean(MallCollectionRefundMapper.class), List.of(gateway), accessService);
        var first = refund("REFUND-FAIL-1", "12000.00");
        first.setChannel("CARD");
        RefundVo failed = service.register(order.getOrderNo(), paid.getCollectionId(), first);
        assertEquals("FAILED", failed.getStatus());
        assertEquals("FAILED", context.getBean(MallCollectionRefundMapper.class).selectById(failed.getRefundId()).getStatus());
        when(gateway.refund(Mockito.any())).thenReturn(new com.folypay.mall.purchase.gateway.MallCollectionGateway.Result(
            "SUCCESS", "MOCK-REFUND-RETRY-1", true, new BigDecimal("12000.00"), "MXN", new BigDecimal("12000.00"), MallTime.now(), null));
        var retry = refund("REFUND-FAIL-2", "12000.00");
        retry.setChannel("CARD");
        RefundVo succeeded = service.register(order.getOrderNo(), paid.getCollectionId(), retry);
        assertEquals("SUCCESS", succeeded.getStatus());
        assertEquals(1, count("mall_collection_refund where status='SUCCESS'"));
        assertEquals(1, count("mall_collection_refund where status='FAILED'"));
        assertEquals("SUCCESS", context.getBean(MallCollectionOrderMapper.class).selectById(paid.getCollectionId()).getStatus());
    }

    @Test
    void vehicleOrderCarriesVinAndRequiresVehicleEvidenceForDelivery() {
        var mapper = context.getBean(com.folypay.mall.purchase.mapper.MallFulfillmentProfileMapper.class);
        var admin = new FulfillmentProfileAdminService(mapper, fulfillmentService);
        var profile = new com.folypay.mall.purchase.domain.MallFulfillmentProfile();
        profile.setProfileCode("VEHICLE_GOODS");
        profile.setProfileType("VEHICLE");
        profile.setScopeType("GOODS");
        profile.setScopeId(GOODS);
        profile.setRequirementsJson("[\"VIN\",\"VEHICLE_IMAGES\",\"EMERGENCY_CONTACT\",\"AUTHORIZATION\",\"CUSTOMER_ACCEPTANCE\"]");
        var vehicleProfile = admin.createVersion(profile);
        admin.enable(vehicleProfile.getProfileId());

        PurchaseProcessVo process = arrivedProcess();
        var create = orderBo("ORDER-VEH", "FULL");
        create.setVehicleVin("VIN-MEX-0001");
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), create);
        assertEquals("VIN-MEX-0001", orderMapper.selectById(order.getOrderId()).getVehicleVin());
        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("COLLECT-VEH");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/cash-veh");
        CollectionVo pending = collectionService.registerOffline(order.getOrderNo(), register);
        collectionService.decideCollection(order.getOrderNo(), pending.getCollectionId(),
            decision("CONFIRM-VEH", true, null));
        String pickupCode = orderMapper.selectById(order.getOrderId()).getPickupCode();
        DeliveryRegisterBo delivery = deliveryBo(pickupCode, "DELIVERY-VEH");
        delivery.setEvidenceRefs(List.of("delivery://store/301/vehicle-1"));
        delivery.setVehicleVin("VIN-MEX-0001");
        delivery.setEmergencyContactName("Ana");
        delivery.setEmergencyContactPhone("+525512345678");
        delivery.setAuthorizationConfirmed(true);
        var noVin = deliveryBo(pickupCode, "DELIVERY-VEH-NO-VIN");
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(), noVin));
        delivery.setAuthorizationConfirmed(false);
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(), delivery));
        delivery.setAuthorizationConfirmed(true);
        delivery.setEvidenceRefs(List.of());
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(), delivery));
        delivery.setEvidenceRefs(List.of("delivery://store/301/vehicle-1"));
        DeliveryVo registered = fulfillmentService.register(order.getOrderNo(), delivery);
        assertEquals("VEHICLE", registered.getProfileType());
        assertEquals("VIN-MEX-0001", orderMapper.selectById(order.getOrderId()).getVehicleVin());
        assertEquals("CONFIRMED", fulfillmentService.decide(order.getOrderNo(), registered.getDeliveryId(),
            decision("CONFIRM-VEH-DELIVERY", true, null)).getStatus());
        assertEquals("WON", processMapper.selectById(process.getProcessId()).getLifecycleStatus());
    }

    @Test
    void legacyStoreDeliveryConfirmRejectsPurchaseFlowOrderBeforeAnyEffect() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-LEGACY", "FULL"));
        MallOrder stored = orderMapper.selectById(order.getOrderId());
        var legacyAccess = Mockito.mock(com.folypay.mall.store.service.StoreAccessService.class);
        var legacyOrders = Mockito.mock(com.folypay.mall.store.service.StoreOrderService.class);
        when(legacyAccess.require("store:delivery:create")).thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
        when(legacyOrders.requireOrder(order.getOrderNo(), STORE)).thenReturn(stored);
        var legacyService = new com.folypay.mall.store.service.StoreDeliveryService(
            legacyAccess, legacyOrders, Mockito.mock(com.folypay.mall.store.service.StoreEvidenceService.class),
            Mockito.mock(com.folypay.mall.store.mapper.StoreEvidenceMapper.class),
            Mockito.mock(com.folypay.mall.store.mapper.StoreDeliveryRequestMapper.class),
            Mockito.mock(com.folypay.mall.store.mapper.StoreOutboxMapper.class),
            orderMapper, Mockito.mock(MallOrderServiceImpl.class),
            Mockito.mock(com.folypay.mall.store.service.StoreAuditService.class), List.of(),
            Mockito.mock(com.folypay.mall.integration.foal.service.FoalOutboxService.class),
            new com.folypay.mall.store.service.StoreWorkbenchProperties());
        assertThrows(ServiceException.class, () -> legacyService.confirm(order.getOrderNo(), null));
        assertEquals("UNPAID", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals(0, count("mall_order_delivery"));
        assertEquals(0, count("mall_purchase_outbox"));
    }

    @Test
    void installmentDeliveryRequiresDownPaymentAcceptedSignedContractAndSchedulesLoanOnce() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-INST", "INSTALLMENT"));
        String pickupCode = orderMapper.selectById(order.getOrderId()).getPickupCode();
        DeliveryRegisterBo delivery = deliveryBo(pickupCode, "DELIVERY-INST");
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(), delivery));
        jdbc.update("update mall_order set down_payment_status='SUCCESS' where order_id=?", order.getOrderId());
        PurchaseCancelBo cancelAfterDownPayment = new PurchaseCancelBo();
        cancelAfterDownPayment.setRequestId("CANCEL-DOWNPAYMENT");
        assertThrows(ServiceException.class, () -> cancellationService.cancelAttempt(process.getProcessNo(),
            order.getOrderNo(), cancelAfterDownPayment));
        assertEquals("PENDING_CREDIT", orderMapper.selectById(order.getOrderId()).getStatus());
        var credit = new com.folypay.credit.api.domain.RemoteCreditGrantStateVo();
        credit.setAccepted(false);
        when(creditService.getCreditGrantState(order.getOrderNo(), CUSTOMER)).thenReturn(credit);
        assertThrows(ServiceException.class, () -> fulfillmentService.register(order.getOrderNo(), delivery));
        credit.setAccepted(true);
        credit.setSigned(true);
        credit.setContractEffective(true);
        credit.setContractNo("C-INST-1");
        credit.setApplyNo("CA-INST-1");
        DeliveryVo registered = fulfillmentService.register(order.getOrderNo(), delivery);
        DeliveryVo confirmed = fulfillmentService.decide(order.getOrderNo(), registered.getDeliveryId(),
            decision("CONFIRM-INST", true, null));
        assertEquals("CONFIRMED", confirmed.getStatus());
        assertEquals("DISBURSING", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals(1, count("mall_purchase_outbox where event_type='LOAN_REQUESTED'"));
        PurchaseProgressVo disbursingProgress = progressService.progress(process.getProcessNo());
        assertEquals("WAIT_LOAN_RESULT", disbursingProgress.getNextAction());
        assertEquals(List.of("RETRY_LOAN"), disbursingProgress.getAllowedActions());
        var notFound = new com.folypay.credit.api.domain.RemoteLoanApplyVo();
        notFound.setStatus("NOT_FOUND");
        var accepted = new com.folypay.credit.api.domain.RemoteLoanApplyVo();
        accepted.setStatus("ACCEPTED");
        when(creditService.queryInstallmentLoan(Mockito.any())).thenReturn(notFound);
        when(creditService.applyInstallmentLoan(Mockito.any())).thenReturn(accepted);
        Mockito.clearInvocations(creditService);
        PurchaseProgressVo retried = progressService.retryLoan(process.getProcessNo(), order.getOrderNo());
        assertEquals("WAIT_LOAN_RESULT", retried.getNextAction());
        Mockito.verify(creditService, Mockito.times(1)).applyInstallmentLoan(Mockito.any());
        fulfillmentService.decide(order.getOrderNo(), registered.getDeliveryId(),
            decision("CONFIRM-INST", true, null));
        assertEquals(1, count("mall_purchase_outbox where event_type='LOAN_REQUESTED'"));
        MallOrderServiceImpl orderDomain = context.getBean(MallOrderServiceImpl.class);
        String loanRequestId = orderMapper.selectById(order.getOrderId()).getLoanRequestId();
        orderDomain.applyLoanResult(order.getOrderNo(), loanRequestId, "ACCEPTED", null, "受理中");
        lifecycleService.recompute(order.getOrderId(), "LOAN_RESULT", loanRequestId);
        assertEquals("DISBURSING", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals("ACTIVE", processMapper.selectById(process.getProcessId()).getLifecycleStatus());
        orderDomain.applyLoanResult(order.getOrderNo(), loanRequestId, "SUCCESS", "BILL-INST-1", "放款成功");
        lifecycleService.recompute(order.getOrderId(), "LOAN_RESULT", loanRequestId);
        assertEquals("REPAYING", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals("WON", processMapper.selectById(process.getProcessId()).getLifecycleStatus());
    }

    @Test
    void unknownOnlineResultRecoversOnlyOriginalTransactionThenSucceedsOnce() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-UNKNOWN", "FULL"));
        var gateway = Mockito.mock(com.folypay.mall.purchase.gateway.MallCollectionGateway.class);
        when(gateway.providerCode()).thenReturn("TEST_UNKNOWN");
        when(gateway.supports("CARD")).thenReturn(true);
        when(gateway.create(Mockito.any())).thenReturn(new com.folypay.mall.purchase.gateway.MallCollectionGateway.Result(
            "UNKNOWN", null, false, new BigDecimal("12000.00"), "MXN", null, null, null));
        when(gateway.query(Mockito.anyString(), Mockito.anyString())).thenReturn(
            new com.folypay.mall.purchase.gateway.MallCollectionGateway.Result("SUCCESS", "CHANNEL-TX-1", true,
                new BigDecimal("12000.00"), "MXN", new BigDecimal("12000.00"), MallTime.now(), null));
        var service = Mockito.spy(new PurchaseOnlineCollectionService(context.getBean(MallPurchaseProperties.class),
            orderMapper, context.getBean(MallCollectionOrderMapper.class),
            context.getBean(MallCollectionRefundMapper.class), lifecycleService, List.of(gateway)));
        doReturn(CUSTOMER).when(service).currentUserId();
        var create = new com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo();
        create.setRequestId("UNKNOWN-1");
        create.setChannel("CARD");
        CollectionVo attempt = service.create(order.getOrderNo(), create);
        assertEquals("UNKNOWN", attempt.getStatus());
        assertEquals("UNKNOWN", service.create(order.getOrderNo(), create).getStatus());
        Mockito.verify(gateway, Mockito.times(1)).create(Mockito.any());
        CollectionVo recovered = service.recover(order.getOrderNo(), attempt.getCollectionId());
        assertEquals("SUCCESS", recovered.getStatus());
        assertEquals("SUCCESS", service.recover(order.getOrderNo(), attempt.getCollectionId()).getStatus());
        Mockito.verify(gateway, Mockito.times(1)).query(Mockito.anyString(), Mockito.anyString());
        assertEquals(1, count("mall_collection_order"));
        assertEquals(1, count("mall_collection_order where status='SUCCESS'"));
    }

    @Test
    void rejectedLoanAfterDeliveryEntersExceptionWithoutRestoringStockAndKeepsDisposition() {
        var create = new PurchaseProcessCreateBo();
        create.setRequestId("PROCESS-LOAN-REJECT");
        create.setEntryType("BUY_IN_STORE");
        create.setTargetStoreId(STORE);
        create.setTargetGoodsId(GOODS);
        PurchaseProcessVo process = processService.create(create);
        jdbc.update("update mall_purchase_process set current_stage='AT_STORE',arrived_store_id=?,"
                + "arrived_at=?,verified_by_employee_id=?,current_employee_id=?,version=version+1 where process_id=?",
            STORE, LocalDateTime.now(), EMPLOYEE, EMPLOYEE, process.getProcessId());
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-LOAN-REJECT", "INSTALLMENT"));
        jdbc.update("update mall_order set down_payment_status='SUCCESS' where order_id=?", order.getOrderId());
        var credit = new com.folypay.credit.api.domain.RemoteCreditGrantStateVo();
        credit.setAccepted(true);
        credit.setSigned(true);
        credit.setContractEffective(true);
        credit.setContractNo("C-REJECT-1");
        when(creditService.getCreditGrantState(order.getOrderNo(), CUSTOMER)).thenReturn(credit);
        String pickupCode = orderMapper.selectById(order.getOrderId()).getPickupCode();
        DeliveryVo registered = fulfillmentService.register(order.getOrderNo(),
            deliveryBo(pickupCode, "DELIVERY-LOAN-REJECT"));
        fulfillmentService.decide(order.getOrderNo(), registered.getDeliveryId(),
            decision("CONFIRM-LOAN-REJECT", true, null));
        MallOrderServiceImpl orderDomain = context.getBean(MallOrderServiceImpl.class);
        String loanRequestId = orderMapper.selectById(order.getOrderId()).getLoanRequestId();
        orderDomain.applyLoanResult(order.getOrderNo(), loanRequestId, "REJECTED", null, "渠道最终拒绝");
        lifecycleService.recompute(order.getOrderId(), "LOAN_RESULT", loanRequestId);
        assertEquals("LOAN_REJECTED", orderMapper.selectById(order.getOrderId()).getStatus());
        assertEquals("EXCEPTION", processMapper.selectById(process.getProcessId()).getCurrentStage());
        assertEquals("ACTIVE", processMapper.selectById(process.getProcessId()).getLifecycleStatus());
        assertEquals("DELIVERED_LOAN_REJECTED", processMapper.selectById(process.getProcessId()).getExceptionCode());
        assertEquals(9, stock());
        assertEquals("CONFIRMED", context.getBean(com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper.class)
            .selectById(registered.getDeliveryId()).getStatus());
        lifecycleService.recordExceptionDisposition(process.getProcessNo(), order.getOrderNo(),
            "RETURN_REFUND", "return://store/301/loan-reject-1", STORE, EMPLOYEE);
        lifecycleService.recordExceptionDisposition(process.getProcessNo(), order.getOrderNo(),
            "RETURN_REFUND", "return://store/301/loan-reject-1", STORE, EMPLOYEE);
        assertEquals(1, count("mall_purchase_process_event where event_type='EXCEPTION_DISPOSITION'"));
        assertThrows(ServiceException.class, () -> lifecycleService.recordExceptionDisposition(process.getProcessNo(),
            order.getOrderNo(), "REOPEN", "x", STORE, EMPLOYEE));
    }

    @Test
    void realSpringTransactionRollsBackOrderStockOutboxAndOnlyDispatchesAfterCommit() {
        PurchaseProcessVo process = arrivedProcess();
        var tx = new org.springframework.transaction.support.TransactionTemplate(
            context.getBean(org.springframework.transaction.PlatformTransactionManager.class));
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            orderService.create(process.getProcessNo(), orderBo("ORDER-ROLLBACK", "INSTALLMENT"));
            throw new IllegalStateException("after order local work failed");
        }));
        assertEquals(0, count("mall_order"));
        assertEquals(0, count("mall_order_item"));
        assertEquals(0, count("mall_purchase_order_request"));
        assertEquals(0, count("mall_purchase_outbox"));
        assertEquals(10, stock());
        assertEquals("AT_STORE", processMapper.selectById(process.getProcessId()).getCurrentStage());
        Mockito.verify(creditService, Mockito.never()).createCreditDraft(Mockito.any());

        var accepted = new com.folypay.credit.api.domain.RemoteCreditVersionVo();
        accepted.setApplyNo("CA-TX-1");
        accepted.setStatus("DRAFT");
        when(creditService.createCreditDraft(Mockito.any())).thenReturn(accepted);
        PurchaseOrderVo created = tx.execute(status -> {
            PurchaseOrderVo result = orderService.create(process.getProcessNo(), orderBo("ORDER-COMMIT", "INSTALLMENT"));
            Mockito.verify(creditService, Mockito.never()).createCreditDraft(Mockito.any());
            return result;
        });
        assertNotNull(created);
        Mockito.verify(creditService, Mockito.times(1)).createCreditDraft(Mockito.any());
        assertEquals(1, count("mall_order"));
        assertEquals(1, count("mall_purchase_outbox"));
        assertEquals(9, stock());
    }

    @Test
    void concurrentRealTransactionsLeaveOnlyOneOrderAndRollbackLoserStock() throws Exception {
        PurchaseProcessVo process = arrivedProcess();
        assertNotNull(org.springframework.test.util.AopTestUtils.getUltimateTargetObject(orderService));
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var ready = new java.util.concurrent.CountDownLatch(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        var errors = new java.util.concurrent.ConcurrentLinkedQueue<Throwable>();
        try {
            java.util.function.Supplier<Boolean> command = () -> {
                try {
                    orderService.create(process.getProcessNo(),
                        orderBo(Thread.currentThread().getName().contains("A") ? "ORDER-CONCURRENT-A" : "ORDER-CONCURRENT-B", "FULL"));
                    return true;
                } catch (RuntimeException exception) {
                    errors.add(exception);
                    return false;
                }
            };
            var f1 = pool.submit(() -> { ready.countDown(); start.await(); return command.get(); });
            var f2 = pool.submit(() -> { ready.countDown(); start.await(); return command.get(); });
            ready.await();
            start.countDown();
            int success = (f1.get() ? 1 : 0) + (f2.get() ? 1 : 0);
            assertEquals(1, success, errors.toString());
            assertEquals(1, count("mall_order"));
            assertEquals(1, count("mall_purchase_order_request"));
            assertEquals(9, stock());
            assertEquals("IN_TRADE", processMapper.selectById(process.getProcessId()).getCurrentStage());
            assertEquals(0, count("mall_purchase_outbox"));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void storeStatusMovesFromPendingThroughProcessingWaitingConfirmationToCompleted() {
        PurchaseProcessVo process = arrivedProcess();
        jdbc.update("update mall_purchase_process set visit_id=71 where process_id=?", process.getProcessId());
        var statusService = new StorePurchaseStatusService(accessService, processMapper, orderMapper,
            context.getBean(MallCollectionOrderMapper.class), context.getBean(com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper.class));
        assertEquals("PROCESSING", statusService.status(process.getProcessNo()).get("code"));
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-STATUS", "FULL"));
        assertEquals("PROCESSING", statusService.status(process.getProcessNo()).get("code"));
        OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
        register.setRequestId("COLLECT-STATUS");
        register.setChannel("CASH");
        register.setAmount(new BigDecimal("12000.00"));
        register.setCurrency("MXN");
        register.setEvidenceRef("receipt://store/301/status");
        CollectionVo pending = collectionService.registerOffline(order.getOrderNo(), register);
        assertEquals("WAITING_CUSTOMER", statusService.status(process.getProcessNo()).get("code"));
        collectionService.decideCollection(order.getOrderNo(), pending.getCollectionId(),
            decision("CONFIRM-STATUS", true, null));
        assertEquals("PROCESSING", statusService.status(process.getProcessNo()).get("code"));
        String pickup = orderMapper.selectById(order.getOrderId()).getPickupCode();
        DeliveryVo delivery = fulfillmentService.register(order.getOrderNo(), deliveryBo(pickup, "DELIVERY-STATUS"));
        assertEquals("WAITING_CUSTOMER", statusService.status(process.getProcessNo()).get("code"));
        fulfillmentService.decide(order.getOrderNo(), delivery.getDeliveryId(),
            decision("CONFIRM-DELIVERY-STATUS", true, null));
        assertEquals("COMPLETED", statusService.status(process.getProcessNo()).get("code"));
    }

    @Test
    void storeStatusReturnsOnlyActiveOrderAndClearsCancelledOrderNumber() {
        PurchaseProcessVo process = arrivedProcess();
        jdbc.update("update mall_purchase_process set visit_id=72 where process_id=?", process.getProcessId());
        var statusService = new StorePurchaseStatusService(accessService, processMapper, orderMapper,
            context.getBean(MallCollectionOrderMapper.class), context.getBean(com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper.class));
        PurchaseOrderVo first = orderService.create(process.getProcessNo(), orderBo("ORDER-ACTIVE-1", "FULL"));
        assertEquals(first.getOrderNo(), statusService.status(process.getProcessNo()).get("orderNo"));

        PurchaseCancelBo cancel = new PurchaseCancelBo();
        cancel.setRequestId("CANCEL-ACTIVE-1");
        cancel.setReason("重新下单");
        cancellationService.cancelAttempt(process.getProcessNo(), first.getOrderNo(), cancel);
        assertNull(statusService.status(process.getProcessNo()).get("orderNo"));

        PurchaseOrderVo second = orderService.create(process.getProcessNo(), orderBo("ORDER-ACTIVE-2", "FULL"));
        assertEquals(second.getOrderNo(), statusService.status(process.getProcessNo()).get("orderNo"));
    }

    @Test
    void adminCanCreateEditAndDisableStoreEmployeeWithBcryptPassword() {
        var employeeMapper = context.getBean(com.folypay.mall.store.mapper.StoreEmployeeMapper.class);
        var mappingMapper = context.getBean(com.folypay.mall.store.mapper.StoreEmployeeStoreMapper.class);
        var service = new com.folypay.mall.service.impl.StoreEmployeeAdminServiceImpl(employeeMapper, mappingMapper,
            context.getBean(com.folypay.mall.mapper.MallStoreMapper.class));
        var bo = new com.folypay.mall.domain.bo.StoreEmployeeBo();
        bo.setUsername("  Mariana.Centro  ");
        bo.setPassword("FolyPay2026!");
        bo.setEmployeeName("Mariana López Vargas");
        bo.setStatus("ENABLE");
        bo.setStoreIds(List.of(STORE));
        bo.setPermissions(List.of("store:visit:verify", "store:order:create"));
        assertTrue(service.create(bo));
        var created = employeeMapper.selectById(bo.getEmployeeId());
        assertEquals("mariana.centro", created.getUsername());
        assertEquals("INTERNAL", created.getChannel());
        assertTrue(created.getPasswordHash().startsWith("$2a$"));
        assertTrue(cn.hutool.crypto.digest.BCrypt.checkpw("FolyPay2026!", created.getPasswordHash()));
        var viewed = service.detail(bo.getEmployeeId());
        assertEquals(List.of(STORE), viewed.getStoreIds());
        assertEquals(List.of("store:visit:verify", "store:order:create"), viewed.getPermissions());
        assertEquals(1, service.list(null, null, "ENABLE", STORE).size());
        assertThrows(ServiceException.class, () -> service.create(bo));

        var edit = new com.folypay.mall.domain.bo.StoreEmployeeBo();
        edit.setEmployeeId(bo.getEmployeeId()); edit.setUsername("mariana.centro");
        edit.setPassword("NuevaClave2026!"); edit.setEmployeeName("Mariana López");
        edit.setStatus("ENABLE"); edit.setStoreIds(List.of(STORE)); edit.setPermissions(List.of("store:*"));
        assertTrue(service.update(edit));
        var updated = employeeMapper.selectById(bo.getEmployeeId());
        assertTrue(cn.hutool.crypto.digest.BCrypt.checkpw("NuevaClave2026!", updated.getPasswordHash()));
        assertEquals(List.of("store:*"), service.detail(bo.getEmployeeId()).getPermissions());

        assertTrue(service.disable(bo.getEmployeeId()));
        assertEquals("DISABLE", employeeMapper.selectById(bo.getEmployeeId()).getStatus());
        assertEquals("DISABLE", mappingMapper.lambda().eq(com.folypay.mall.store.domain.StoreEmployeeStore::getEmployeeId,
            bo.getEmployeeId()).one().getStatus());
    }

    @Test
    void committedPendingOutboxSurvivesLostDispatcherAndRecoversSameCommandAfterRestart() {
        PurchaseProcessVo process = arrivedProcess();
        Object target = org.springframework.test.util.AopTestUtils.getTargetObject(orderService);
        Object original = org.springframework.test.util.ReflectionTestUtils.getField(target, "outboxDispatcher");
        org.springframework.test.util.ReflectionTestUtils.setField(target, "outboxDispatcher", null);
        PurchaseOrderVo order;
        try {
            // 模拟事务提交后、调用远程投递前进程退出：本地订单和 PENDING Outbox 已提交，但没有 afterCommit 投递。
            order = orderService.create(process.getProcessNo(), orderBo("ORDER-CRASH", "INSTALLMENT"));
            assertEquals(1, count("mall_order"));
            assertEquals(1, count("mall_purchase_outbox where status='PENDING' and attempt_count=0"));
            var pendingRow = context.getBean(MallPurchaseOutboxMapper.class).lambda()
                .eq(MallPurchaseOutbox::getStatus, "PENDING").one();
            assertEquals("PENDING", pendingRow.getStatus());
            assertFalse(pendingRow.getNextRetryTime().isAfter(MallTime.now()));
            assertEquals(9, stock());
        } finally {
            org.springframework.test.util.ReflectionTestUtils.setField(target, "outboxDispatcher", original);
        }
        var accepted = new com.folypay.credit.api.domain.RemoteCreditVersionVo();
        accepted.setApplyNo("CA-RECOVERED");
        accepted.setStatus("DRAFT");
        accepted.setMallOrderNo(order.getOrderNo());
        accepted.setCustomerUserId(CUSTOMER);
        accepted.setVersion(1);
        when(creditService.createCreditDraft(Mockito.any())).thenReturn(accepted);
        int recovered = context.getBean(PurchaseOutboxDispatcher.class).dispatchPending(100);
        assertEquals(1, recovered);
        assertEquals("CA-RECOVERED", orderMapper.selectById(order.getOrderId()).getCreditApplyNo());
        assertEquals(1, count("mall_purchase_outbox where status='SUCCESS'"));
        Mockito.verify(creditService, Mockito.times(1)).createCreditDraft(Mockito.any());
        assertEquals(0, context.getBean(PurchaseOutboxDispatcher.class).dispatchPending(100));
        assertEquals(1, count("mall_order"));
        assertEquals(1, count("mall_purchase_outbox"));
    }

    @Test
    void fullPhoneFlowFromScheduledPassToWonForOfflineAndMockOnline() {
        var visitService = new StoreVisitService(context.getBean(MallPurchaseProperties.class), accessService,
            processMapper, context.getBean(com.folypay.mall.purchase.mapper.MallVisitPassMapper.class),
            context.getBean(com.folypay.mall.purchase.mapper.MallStoreVisitMapper.class),
            context.getBean(com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper.class));
        for (String mode : List.of("OFFLINE", "ONLINE")) {
            var create = new PurchaseProcessCreateBo();
            create.setRequestId("PROCESS-E2E-" + mode);
            create.setEntryType("APPOINTMENT_VISIT");
            create.setTargetStoreId(STORE);
            create.setTargetGoodsId(GOODS);
            PurchaseProcessVo flow = processService.create(create);
            com.folypay.mall.purchase.domain.vo.VisitPassVo pass = processService.generateVisitPass(flow.getProcessNo());
            var verify = new com.folypay.mall.purchase.domain.bo.StoreVisitVerifyBo();
            verify.setPassCode(pass.getPassCode());
            verify.setRequestId("VERIFY-E2E-" + mode);
            visitService.verify(flow.getProcessNo(), verify);
            assertEquals("AT_STORE", processMapper.selectById(flow.getProcessId()).getCurrentStage());
            PurchaseOrderVo order = orderService.create(flow.getProcessNo(), orderBo("ORDER-E2E-" + mode, "FULL"));
            assertEquals(CUSTOMER, orderMapper.selectById(order.getOrderId()).getUserId());
            if ("OFFLINE".equals(mode)) {
                OfflineCollectionRegisterBo register = new OfflineCollectionRegisterBo();
                register.setRequestId("COLLECT-E2E");
                register.setChannel("CASH");
                register.setAmount(new BigDecimal("12000.00"));
                register.setCurrency("MXN");
                register.setEvidenceRef("receipt://store/301/e2e-offline");
                CollectionVo pending = collectionService.registerOffline(order.getOrderNo(), register);
                collectionService.decideCollection(order.getOrderNo(), pending.getCollectionId(),
                    decision("CONFIRM-E2E-OFFLINE", true, null));
            } else {
                var online = new com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo();
                online.setRequestId("ONLINE-E2E");
                online.setChannel("CARD");
                CollectionVo attempt = onlineCollectionService.create(order.getOrderNo(), online);
                onlineCollectionService.mockSuccess(order.getOrderNo(), attempt.getCollectionId());
            }
            String pickupCode = orderMapper.selectById(order.getOrderId()).getPickupCode();
            DeliveryVo delivery = fulfillmentService.register(order.getOrderNo(),
                deliveryBo(pickupCode, "DELIVERY-E2E-" + mode));
            fulfillmentService.decide(order.getOrderNo(), delivery.getDeliveryId(),
                decision("CONFIRM-DELIVERY-E2E-" + mode, true, null));
            assertEquals("WON", processMapper.selectById(flow.getProcessId()).getLifecycleStatus());
            assertEquals("COMPLETED", orderMapper.selectById(order.getOrderId()).getStatus());
            assertEquals(1, deliveryMapperCount(order.getOrderId(), "CONFIRMED"));
            assertEquals(1, count("mall_collection_order where order_id=" + order.getOrderId() + " and status='SUCCESS'"));
        }
        assertEquals(8, stock());
    }

    private int deliveryMapperCount(Long orderId, String status) {
        return Math.toIntExact(context.getBean(com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper.class)
            .lambda().eq(com.folypay.mall.purchase.domain.MallOrderDelivery::getOrderId, orderId)
            .eq(com.folypay.mall.purchase.domain.MallOrderDelivery::getStatus, status).count());
    }

    @Test
    void orderRejectsNotArrivedWrongStoreOffShelfAndInsufficientStock() {
        PurchaseProcessCreateBo create = new PurchaseProcessCreateBo();
        create.setRequestId("PROCESS-REJECT");
        create.setEntryType("BUY_IN_STORE");
        create.setTargetStoreId(STORE);
        create.setTargetGoodsId(GOODS);
        PurchaseProcessVo intent = processService.create(create);
        assertThrows(ServiceException.class, () -> orderService.create(intent.getProcessNo(), orderBo("O1", "FULL")));
        assertEquals(0, count("mall_order"));

        PurchaseProcessVo arrived = arrivedProcess();
        when(accessService.require("store:order:create"))
            .thenReturn(new StoreSession(EMPLOYEE, 999L, Set.of("*")));
        assertThrows(ServiceException.class, () -> orderService.create(arrived.getProcessNo(), orderBo("O2", "FULL")));
        when(accessService.require("store:order:create"))
            .thenReturn(new StoreSession(EMPLOYEE, STORE, Set.of("*")));
        goodsMapper.selectById(GOODS).setStatus("OFF_SHELF");
        MallGoods offShelf = goodsMapper.selectById(GOODS);
        offShelf.setStatus("OFF_SHELF");
        goodsMapper.updateById(offShelf);
        assertThrows(ServiceException.class, () -> orderService.create(arrived.getProcessNo(), orderBo("O3", "FULL")));
        offShelf.setStatus("ON_SHELF");
        offShelf.setStockQuantity(0);
        goodsMapper.updateById(offShelf);
        assertThrows(ServiceException.class, () -> orderService.create(arrived.getProcessNo(), orderBo("O4", "FULL")));
        assertEquals(0, count("mall_order"));
        assertEquals(0, stock());
        assertEquals(0, count("mall_purchase_outbox"));
    }

    private record ProcessFixture(PurchaseProcessVo process, String ignored) { }

    private ProcessFixture arrivedFixture(PurchaseProcessVo flow) {
        jdbc.update("update mall_purchase_process set current_stage='AT_STORE',arrived_store_id=?,"
                + "arrived_at=?,verified_by_employee_id=?,current_employee_id=?,version=version+1 where process_id=?",
            STORE, LocalDateTime.now(), EMPLOYEE, EMPLOYEE, flow.getProcessId());
        return new ProcessFixture(flow, null);
    }

    private PurchaseProcessVo arrivedProcess() {
        PurchaseProcessCreateBo create = new PurchaseProcessCreateBo();
        create.setRequestId("PROCESS-1");
        create.setEntryType("BUY_IN_STORE");
        create.setTargetStoreId(STORE);
        create.setTargetGoodsId(GOODS);
        PurchaseProcessVo flow = processService.create(create);
        jdbc.update("update mall_purchase_process set current_stage='AT_STORE',arrived_store_id=?,"
                + "arrived_at=?,verified_by_employee_id=?,current_employee_id=?,version=version+1 where process_id=?",
            STORE, LocalDateTime.now(), EMPLOYEE, EMPLOYEE, flow.getProcessId());
        return flow;
    }

    private PurchaseOrderCreateBo orderBo(String requestId, String payType) {
        PurchaseOrderCreateBo bo = new PurchaseOrderCreateBo();
        bo.setRequestId(requestId);
        bo.setPayType(payType);
        bo.setDownPayment(new BigDecimal("2000.00"));
        bo.setInstallmentTerm(12);
        bo.setDocumentType("INE");
        bo.setDocumentNumber("DOC-7");
        bo.setContactName("Ana");
        bo.setContactPhone("+525512345678");
        AppOrderCreateBo.Item item = new AppOrderCreateBo.Item();
        item.setGoodsId(GOODS);
        item.setQuantity(1);
        bo.setItems(List.of(item));
        return bo;
    }

    private OfflineRefundRegisterBo refund(String requestId, String amount) {
        OfflineRefundRegisterBo refund = new OfflineRefundRegisterBo();
        refund.setRequestId(requestId);
        refund.setChannel("CASH");
        refund.setAmount(new BigDecimal(amount));
        refund.setCurrency("MXN");
        refund.setEvidenceRef("receipt");
        return refund;
    }

    private CollectionDecisionBo decision(String requestId, boolean confirmed, String reason) {
        CollectionDecisionBo bo = new CollectionDecisionBo();
        bo.setRequestId(requestId);
        bo.setConfirmed(confirmed);
        bo.setReason(reason);
        return bo;
    }

    private DeliveryRegisterBo deliveryBo(String pickupCode, String requestId) {
        DeliveryRegisterBo bo = new DeliveryRegisterBo();
        bo.setRequestId(requestId);
        bo.setPickupCode(pickupCode);
        bo.setRecipientName("Ana");
        bo.setItemIdentifiers(List.of("IMEI-9001-001"));
        bo.setEvidenceRefs(List.of("delivery://store/301/phone-1"));
        return bo;
    }

    private void seedStoreAndGoods() {
        MallStore store = new MallStore();
        store.setStoreId(STORE);
        store.setNameEs("Sucursal Centro");
        store.setNameZh("中心店");
        store.setNameEn("Center");
        store.setStatus("ENABLE");
        store.setSupportPickup("1");
        store.setIvaRate(new BigDecimal("16.00"));
        context.getBean(MallStoreMapper.class).insert(store);
        MallGoods goods = new MallGoods();
        goods.setGoodsId(GOODS);
        goods.setCategoryId(1L);
        goods.setGoodsCode("PHONE-1");
        goods.setNameEs("Teléfono");
        goods.setNameZh("手机");
        goods.setNameEn("Phone");
        goods.setPrice(new BigDecimal("12000.00"));
        goods.setStockQuantity(10);
        goods.setStatus("ON_SHELF");
        goodsMapper.insert(goods);
    }

    private int stock() {
        return goodsMapper.selectById(GOODS).getStockQuantity();
    }

    private long count(String where) {
        return jdbc.queryForObject("select count(*) from " + where, Long.class);
    }

    private Path script() {
        Path current = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6; i++) {
            Path candidate = current.resolve("script/sql/legacy/postgres/ry-mall-online-offline-purchase.sql");
            if (Files.exists(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("找不到迁移脚本");
    }

    private static void createTable(JdbcTemplate jdbc, Class<?> entityType, String... skip) {
        String table = entityType.getAnnotation(TableName.class).value();
        List<Field> fields = new ArrayList<>();
        for (Class<?> type = entityType; type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())
                    || List.of(skip).contains(field.getName())) {
                    continue;
                }
                TableField tableField = field.getAnnotation(TableField.class);
                if (tableField == null || tableField.exist()) {
                    fields.add(field);
                }
            }
        }
        jdbc.execute("create table " + table + " (" + fields.stream()
            .map(PurchaseOrderAndCollectionH2Test::column).reduce((a, b) -> a + "," + b).orElseThrow() + ")");
    }

    private static String column(Field field) {
        TableId id = field.getAnnotation(TableId.class);
        String name = id != null ? id.value() : field.getName().replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
        String type = field.getType() == Long.class ? "BIGINT" : field.getType() == Integer.class ? "INT"
            : field.getType() == BigDecimal.class ? "DECIMAL(18,2)"
            : field.getType() == LocalDateTime.class || field.getType() == LocalDate.class ? "TIMESTAMP"
            : field.getType() == String.class ? ("delFlag".equals(field.getName()) ? "CHAR(1)" : "VARCHAR(10000)")
            : null;
        if (type == null) {
            throw new IllegalArgumentException("不支持的测试字段:" + field);
        }
        return name + " " + type + (id != null ? " PRIMARY KEY" : "")
            + ("delFlag".equals(field.getName()) ? " DEFAULT '0'" : "")
            + ("version".equals(field.getName()) ? " DEFAULT 0" : "");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    @MapperScan({"com.folypay.mall.purchase.mapper", "com.folypay.mall.mapper", "com.folypay.mall.store.mapper"})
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
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }

        @Bean
        DataSourceTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }

        @Bean
        MallPurchaseProperties purchaseProperties() {
        MallPurchaseProperties properties = new MallPurchaseProperties();
        properties.setEnabled(true);
        properties.setMockOnlineEnabled(true);
            return properties;
        }

        @Bean
        MallInstallmentProperties installmentProperties() {
            MallInstallmentProperties properties = new MallInstallmentProperties();
            properties.getJourney().setEnabled(true);
            return properties;
        }

        @Bean
        MallCreditService creditService() {
            return Mockito.mock(MallCreditService.class);
        }

        @Bean
        StoreAccessService accessService() {
            return Mockito.mock(StoreAccessService.class);
        }

        @Bean
        MallOrderServiceImpl orderDomain(MallOrderMapper orderMapper, MallOrderItemMapper itemMapper,
                                         MallGoodsMapper goodsMapper, MallCreditService creditService) {
            return new MallOrderServiceImpl(orderMapper, itemMapper, goodsMapper, creditService);
        }

        @Bean
        MallPurchaseOutboxService outboxService(
            com.folypay.mall.purchase.mapper.MallPurchaseOutboxMapper outboxMapper, JsonMapper jsonMapper) {
            return new MallPurchaseOutboxService(outboxMapper, jsonMapper);
        }

        @Bean
        AppPurchaseProcessService processService(MallPurchaseProperties properties,
                                                 MallPurchaseProcessMapper processMapper,
                                                 com.folypay.mall.purchase.mapper.MallVisitPassMapper passMapper,
                                                 com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper eventMapper,
                                                 MallStoreMapper storeMapper, MallGoodsMapper goodsMapper) {
            return new AppPurchaseProcessService(properties, processMapper, passMapper, eventMapper, storeMapper, goodsMapper);
        }

        @Bean
        PurchaseOrderService purchaseOrderService(MallPurchaseProperties purchaseProperties,
                                                  MallInstallmentProperties installmentProperties,
                                                  StoreAccessService accessService,
                                                  MallPurchaseProcessMapper processMapper,
                                                  com.folypay.mall.purchase.mapper.MallPurchaseOrderRequestMapper requestMapper,
                                                  com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper eventMapper,
                                                  MallPurchaseOutboxService outboxService, MallOrderMapper orderMapper,
                                                  MallOrderItemMapper itemMapper, MallGoodsMapper goodsMapper,
                                                  MallStoreMapper storeMapper, MallOrderServiceImpl orderDomain) {
            return new PurchaseOrderService(purchaseProperties, installmentProperties, accessService, processMapper,
                requestMapper, eventMapper, outboxService, orderMapper, itemMapper, goodsMapper, storeMapper, orderDomain);
        }

        @Bean
        PurchaseCollectionService collectionService(MallPurchaseProperties properties, StoreAccessService accessService,
                                                    MallOrderMapper orderMapper, MallCollectionOrderMapper collectionMapper,
                                                    MallCollectionRefundMapper refundMapper) {
            return new PurchaseCollectionService(properties, accessService, orderMapper, collectionMapper, refundMapper);
        }

        @Bean
        PurchaseProcessLifecycleService lifecycleService(MallOrderMapper orderMapper,
                                                         MallPurchaseProcessMapper processMapper,
                                                         com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper deliveryMapper,
                                                         MallCollectionOrderMapper collectionMapper,
                                                         MallCollectionRefundMapper refundMapper,
                                                         com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper eventMapper) {
            return new PurchaseProcessLifecycleService(orderMapper, processMapper, deliveryMapper, collectionMapper,
                refundMapper, eventMapper);
        }

        @Bean
        PurchaseFulfillmentService fulfillmentService(MallPurchaseProperties properties, StoreAccessService accessService,
                                                      MallOrderMapper orderMapper, MallOrderItemMapper itemMapper,
                                                      MallGoodsMapper goodsMapper,
                                                      com.folypay.mall.purchase.mapper.MallFulfillmentProfileMapper profileMapper,
                                                      com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper deliveryMapper,
                                                      MallCollectionOrderMapper collectionMapper,
                                                      MallCollectionRefundMapper refundMapper,
                                                      PurchaseProcessLifecycleService lifecycleService,
                                                      MallPurchaseOutboxService outboxService,
                                                      MallCreditService mallCreditService,
                                                      MallOrderServiceImpl orderDomain, JsonMapper jsonMapper) {
            return new PurchaseFulfillmentService(properties, accessService, orderMapper, itemMapper, goodsMapper,
                profileMapper, deliveryMapper, collectionMapper, refundMapper, lifecycleService, outboxService,
                mallCreditService, orderDomain, jsonMapper);
        }

        @Bean
        PurchaseCancellationService cancellationService(MallPurchaseProcessMapper processMapper,
                                                        MallOrderMapper orderMapper,
                                                        MallCollectionOrderMapper collectionMapper,
                                                        MallCollectionRefundMapper refundMapper,
                                                        com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper deliveryMapper,
                                                        com.folypay.mall.purchase.mapper.MallPurchaseOutboxMapper outboxMapper,
                                                        com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper eventMapper,
                                                        MallOrderServiceImpl orderDomain,
                                                        PurchaseProcessLifecycleService lifecycleService) {
            return new PurchaseCancellationService(processMapper, orderMapper, collectionMapper, refundMapper,
                deliveryMapper, outboxMapper, eventMapper, orderDomain, lifecycleService);
        }

        @Bean
        PurchaseOutboxDispatcher outboxDispatcher(MallPurchaseOutboxMapper outboxMapper, MallOrderMapper orderMapper,
                                                  MallOrderItemMapper itemMapper, MallGoodsMapper goodsMapper,
                                                  MallCreditService creditService,
                                                  MallOrderServiceImpl orderDomain,
                                                  PurchaseProcessLifecycleService lifecycleService,
                                                  JsonMapper jsonMapper) {
            return new PurchaseOutboxDispatcher(outboxMapper, orderMapper, itemMapper, goodsMapper, creditService,
                orderDomain, lifecycleService, jsonMapper);
        }

        @Bean
        AppPurchaseQueryService appPurchaseQueryService(MallPurchaseProcessMapper processMapper,
                                                        MallOrderMapper orderMapper,
                                                        com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper deliveryMapper,
                                                        MallOrderServiceImpl orderDomain, JsonMapper jsonMapper) {
            return new AppPurchaseQueryService(processMapper, orderMapper, deliveryMapper, orderDomain, jsonMapper);
        }

        @Bean
        PurchaseProgressService progressService(MallPurchaseProcessMapper processMapper, MallOrderMapper orderMapper,
                                                MallCollectionOrderMapper collectionMapper,
                                                com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper deliveryMapper,
                                                MallCreditService creditService, MallOrderServiceImpl orderDomain) {
            return new PurchaseProgressService(processMapper, orderMapper, collectionMapper, deliveryMapper,
                creditService, orderDomain);
        }

        @Bean
        com.folypay.mall.purchase.gateway.MockMallCollectionGateway mockMallCollectionGateway(MallPurchaseProperties properties) {
            return new com.folypay.mall.purchase.gateway.MockMallCollectionGateway(properties);
        }

        @Bean
        PurchaseOnlineCollectionService onlineCollectionService(MallPurchaseProperties properties,
                                                                MallOrderMapper orderMapper,
                                                                MallCollectionOrderMapper collectionMapper,
                                                                MallCollectionRefundMapper refundMapper,
                                                                PurchaseProcessLifecycleService lifecycleService,
                                                                com.folypay.mall.purchase.gateway.MockMallCollectionGateway gateway) {
            return new PurchaseOnlineCollectionService(properties, orderMapper, collectionMapper, refundMapper,
                lifecycleService, List.of(gateway));
        }

        @Bean
        PurchaseOnlineRefundService onlineRefundService(MallOrderMapper orderMapper,
                                                        MallCollectionOrderMapper collectionMapper,
                                                        MallCollectionRefundMapper refundMapper,
                                                        com.folypay.mall.store.service.StoreAccessService accessService,
                                                        com.folypay.mall.purchase.gateway.MockMallCollectionGateway gateway) {
            return new PurchaseOnlineRefundService(orderMapper, collectionMapper, refundMapper,
                List.of(gateway), accessService);
        }
    }
}
