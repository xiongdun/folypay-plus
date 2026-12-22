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
import org.mockito.Mockito;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
    private PurchaseOnlineCollectionService onlineCollectionService;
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
        }
        context = new AnnotationConfigApplicationContext(TestConfig.class);
        jdbc = context.getBean(JdbcTemplate.class);
        processService = Mockito.spy(context.getBean(AppPurchaseProcessService.class));
        doReturn(CUSTOMER).when(processService).currentUserId();
        orderService = context.getBean(PurchaseOrderService.class);
        collectionService = Mockito.spy(context.getBean(PurchaseCollectionService.class));
        doReturn(CUSTOMER).when(collectionService).currentUserId();
        fulfillmentService = Mockito.spy(context.getBean(PurchaseFulfillmentService.class));
        doReturn(CUSTOMER).when(fulfillmentService).currentUserId();
        cancellationService = Mockito.spy(context.getBean(PurchaseCancellationService.class));
        doReturn(CUSTOMER).when(cancellationService).currentUserId();
        lifecycleService = context.getBean(PurchaseProcessLifecycleService.class);
        outboxDispatcher = context.getBean(PurchaseOutboxDispatcher.class);
        creditService = context.getBean(MallCreditService.class);
        progressService = context.getBean(PurchaseProgressService.class);
        onlineCollectionService = Mockito.spy(context.getBean(PurchaseOnlineCollectionService.class));
        doReturn(CUSTOMER).when(onlineCollectionService).currentUserId();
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
    void mockOnlinePaymentUsesSameSuccessConstraintWithoutCreditPayment() {
        PurchaseProcessVo process = arrivedProcess();
        PurchaseOrderVo order = orderService.create(process.getProcessNo(), orderBo("ORDER-1", "FULL"));
        var create = new com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo();
        create.setRequestId("ONLINE-1");
        create.setChannel("CARD");
        CollectionVo attempt = onlineCollectionService.create(order.getOrderNo(), create);
        assertEquals("WAIT_PAY", attempt.getStatus());
        CollectionVo success = onlineCollectionService.mockSuccess(order.getOrderNo(), attempt.getCollectionId());
        assertEquals("SUCCESS", success.getStatus());
        assertEquals("SUCCESS", onlineCollectionService.mockSuccess(order.getOrderNo(), attempt.getCollectionId()).getStatus());
        assertEquals(1, count("mall_collection_order where status='SUCCESS'"));
        assertEquals(0, count("mall_purchase_outbox where event_type like '%LOAN%'"));
        create.setRequestId("ONLINE-2");
        assertThrows(ServiceException.class, () -> onlineCollectionService.create(order.getOrderNo(), create));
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
    @MapperScan({"com.folypay.mall.purchase.mapper", "com.folypay.mall.mapper"})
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
            properties.setProductId(100L);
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
                                                      MallCreditService mallCreditService, JsonMapper jsonMapper) {
            return new PurchaseFulfillmentService(properties, accessService, orderMapper, itemMapper, goodsMapper,
                profileMapper, deliveryMapper, collectionMapper, refundMapper, lifecycleService, outboxService,
                mallCreditService, jsonMapper);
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
                                                  MallInstallmentProperties installmentProperties,
                                                  MallOrderServiceImpl orderDomain,
                                                  PurchaseProcessLifecycleService lifecycleService,
                                                  JsonMapper jsonMapper) {
            return new PurchaseOutboxDispatcher(outboxMapper, orderMapper, itemMapper, goodsMapper, creditService,
                installmentProperties, orderDomain, lifecycleService, jsonMapper);
        }

        @Bean
        PurchaseProgressService progressService(MallPurchaseProcessMapper processMapper, MallOrderMapper orderMapper,
                                                MallCollectionOrderMapper collectionMapper,
                                                com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper deliveryMapper,
                                                MallCreditService creditService) {
            return new PurchaseProgressService(processMapper, orderMapper, collectionMapper, deliveryMapper, creditService);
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
    }
}
