package com.folypay.mall.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallOrderDelivery;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.impl.AppOrderServiceImpl;
import com.folypay.mall.store.mapper.StoreOrderRequestMapper;
import com.folypay.mall.store.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreOrderServiceTest {
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 20, 10, 0);
    private static final LocalDateTime ARRIVED_AT = LocalDateTime.of(2026, 12, 20, 9, 50);
    private static final LocalDateTime LATER = LocalDateTime.of(2026, 12, 20, 11, 0);

    @Mock private StoreAccessService accessService;
    @Mock private StoreOrderRequestMapper requestMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private MallPurchaseProcessMapper purchaseProcessMapper;
    @Mock private MallOrderItemMapper orderItemMapper;
    @Mock private MallCollectionOrderMapper collectionMapper;
    @Mock private MallOrderDeliveryMapper deliveryMapper;
    @Mock private AppOrderServiceImpl appOrderService;
    @Mock private StoreAuditService auditService;
    @Mock private com.folypay.mall.service.IMallOrderService mallOrderService;

    @Test
    void timelineIsRebuiltFromLatestServerStateAndNeverMovesBackward() {
        stubSession();
        MallOrder order = order(1L, "MO1", PayTypeEnum.INSTALLMENT.getCode(), OrderStatusEnum.REPAYING.getCode());
        order.setRepayStartTime(LATER);
        when(orderMapper.selectOne(any())).thenReturn(order);

        StoreWorkbenchModels.TimelineResponse result = service().timeline("MO1");

        assertEquals(40, result.getCurrentRank());
        assertEquals("REPAYING", result.getCurrentStatus());
        assertEquals("REPAYMENT", result.getCurrentStep());
        assertTrue(result.getEntries().stream().allMatch(StoreWorkbenchModels.TimelineEntry::isReached));
        assertEquals("REPAYING", result.getEntries().getLast().getCode());
    }

    @Test
    void workbenchOrderResponseDoesNotExposeCustomerPickupCode() {
        stubSession();
        MallOrder order = order(1L, "MO1", PayTypeEnum.CASH_ON_PICKUP.getCode(), OrderStatusEnum.UNPAID.getCode());
        order.setPickupCode("789812");
        when(orderMapper.selectOne(any())).thenReturn(order);
        String json = JsonMapper.builder().build().writeValueAsString(service().getOrder("MO1"));
        assertFalse(json.contains("pickupCode"));
        assertFalse(json.contains("789812"));
    }

    @Test
    void summaryEnrichesFlowAndLegacyOrdersInBatchWithoutPickupCode() {
        stubSession();
        MallOrder flow = order(1L, "MP1", PayTypeEnum.FULL.getCode(), OrderStatusEnum.UNPAID.getCode());
        flow.setPurchaseProcessId(9L);
        flow.setDeliverTime(LATER);
        flow.setPickupCode("PICK-1");
        MallOrder legacy = order(2L, "MO2", PayTypeEnum.CASH_ON_PICKUP.getCode(), OrderStatusEnum.UNPAID.getCode());
        legacy.setPickupCode("PICK-2");
        when(orderMapper.selectList(any())).thenReturn(List.of(flow, legacy));
        MallPurchaseProcess process = process("AT_STORE", "ACTIVE", null);
        when(purchaseProcessMapper.selectList(any())).thenReturn(List.of(process));
        when(orderItemMapper.selectList(any())).thenReturn(List.of(
            item(1L, "手机", "Teléfono", "Phone", 2),
            item(2L, "配件", "Accesorio", "Accessory", 1)
        ));

        List<StoreWorkbenchModels.OrderSummary> summaries = service().listOrders(null, null, false, null, null, null);

        assertEquals(2, summaries.size());
        StoreWorkbenchModels.OrderSummary flowSummary = summaries.getFirst();
        assertEquals(9L, flowSummary.getPurchaseProcessId());
        assertEquals("PP1", flowSummary.getProcessNo());
        assertEquals("FULL", flowSummary.getPayType());
        assertEquals("手机", flowSummary.getGoodsNameZh());
        assertEquals("Teléfono", flowSummary.getGoodsNameEs());
        assertEquals("Phone", flowSummary.getGoodsNameEn());
        assertEquals(2, flowSummary.getGoodsQuantity());
        assertEquals("Ana", flowSummary.getCustomerName());
        assertEquals("5551234567", flowSummary.getCustomerPhone());
        assertEquals(LATER, flowSummary.getDeliverTime());
        StoreWorkbenchModels.OrderSummary legacySummary = summaries.getLast();
        assertNull(legacySummary.getPurchaseProcessId());
        assertNull(legacySummary.getProcessNo());
        assertEquals("CASH_ON_PICKUP", legacySummary.getPayType());
        assertEquals("配件", legacySummary.getGoodsNameZh());
        assertEquals(1, legacySummary.getGoodsQuantity());
        verify(purchaseProcessMapper, times(1)).selectList(any());
        verify(orderItemMapper, times(1)).selectList(any());
        verify(auditService, times(2)).record(any(), any(), org.mockito.ArgumentMatchers.isNull(),
            eq("ORDER_VIEW_SENSITIVE"), org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull(),
            any(), org.mockito.ArgumentMatchers.isNull(), contains("full customer contact"));
        String json = JsonMapper.builder().build().writeValueAsString(summaries);
        assertFalse(json.contains("pickupCode"));
        assertFalse(json.contains("PICK-1"));
        assertFalse(json.contains("PICK-2"));
    }

    @Test
    void pickupListIncludesInstallmentPickupOrdersAndFullAssistedUnpaidOrders() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""), MallOrder.class);
        stubSession();
        when(orderMapper.selectList(any())).thenReturn(List.of());

        service().listOrders(null, null, true, null, null, null);

        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MallOrder>> captor =
            org.mockito.ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class);
        verify(orderMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("pay_type"));
        assertTrue(sql.contains("source"));
        assertTrue(sql.contains("OR") || sql.toUpperCase().contains("OR"));
        List<String> params = captor.getValue().getParamNameValuePairs().values().stream()
            .map(String::valueOf).toList();
        assertTrue(params.contains("STORE_ASSISTED"));
        assertTrue(params.contains("INSTALLMENT"));
        assertTrue(params.contains("FULL"));
        assertTrue(params.contains("CREDIT_APPROVED"));
        assertTrue(params.contains("DISBURSING"));
        assertTrue(params.contains("UNPAID"));
    }

    @Test
    void fullFlowOrderTimelineShowsOnlyReachedStages() {
        MallOrder order = flowFullOrder(OrderStatusEnum.UNPAID.getCode());
        MallPurchaseProcess process = process("AT_STORE", "ACTIVE", null);

        StoreWorkbenchModels.TimelineResponse created = fullTimeline(order, process, List.of(), List.of());
        assertEquals("PENDING_PAYMENT", created.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PENDING_PAYMENT"), codes(created));
        assertTrue(created.getEntries().stream().noneMatch(e -> e.getCode().equals("DISBURSING")
            || e.getCode().equals("REPAYMENT") || e.getCode().equals("UNKNOWN")));

        MallCollectionOrder pending = collection("WAIT_CONFIRM", null);
        StoreWorkbenchModels.TimelineResponse waitingConfirm = fullTimeline(order, process,
            List.of(pending), List.of());
        assertEquals("COLLECTION_PENDING", waitingConfirm.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "COLLECTION_PENDING"), codes(waitingConfirm));

        MallCollectionOrder success = collection("SUCCESS", LATER);
        StoreWorkbenchModels.TimelineResponse paid = fullTimeline(order, process, List.of(success), List.of());
        assertEquals("PAID", paid.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PAID"), codes(paid));

        MallOrderDelivery pendingDelivery = delivery("WAIT_CUSTOMER_CONFIRM", null);
        StoreWorkbenchModels.TimelineResponse deliveryPending = fullTimeline(order, process,
            List.of(success), List.of(pendingDelivery));
        assertEquals("DELIVERY_PENDING", deliveryPending.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PAID", "DELIVERY_PENDING"), codes(deliveryPending));

        order.setStatus(OrderStatusEnum.COMPLETED.getCode());
        order.setFinishTime(LATER);
        MallOrderDelivery confirmedDelivery = delivery("CONFIRMED", LATER);
        StoreWorkbenchModels.TimelineResponse completed = fullTimeline(order,
            process("IN_TRADE", "WON", null), List.of(success), List.of(confirmedDelivery));
        assertEquals("COMPLETED", completed.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PAID", "DELIVERY_CONFIRMED", "COMPLETED"), codes(completed));
    }

    @Test
    void fullFlowOrderTimelineShowsCancelledOrExceptionTerminalFacts() {
        MallOrder cancelled = flowFullOrder(OrderStatusEnum.CANCELLED.getCode());
        cancelled.setCancelTime(LATER);
        StoreWorkbenchModels.TimelineResponse cancelledTimeline = fullTimeline(cancelled,
            process("AT_STORE", "ACTIVE", null), List.of(), List.of());
        assertEquals("CANCELLED", cancelledTimeline.getCurrentStep());
        assertEquals("CANCELLED", cancelledTimeline.getEntries().getLast().getCode());

        MallOrder active = flowFullOrder(OrderStatusEnum.UNPAID.getCode());
        MallCollectionOrder success = collection("SUCCESS", LATER);
        StoreWorkbenchModels.TimelineResponse exceptionTimeline = fullTimeline(active,
            process("EXCEPTION", "ACTIVE", "DUPLICATE_COLLECTION_SUCCESS"), List.of(success), List.of());
        assertEquals("EXCEPTION", exceptionTimeline.getCurrentStep());
        assertEquals("EXCEPTION", exceptionTimeline.getEntries().getLast().getCode());
    }

    @Test
    void timelineRebuildsFromLatestFactsInsteadOfReusingPreviousResponse() {
        stubSession();
        MallOrder order = flowFullOrder(OrderStatusEnum.UNPAID.getCode());
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(purchaseProcessMapper.selectById(any())).thenReturn(process("AT_STORE", "ACTIVE", null));
        MallCollectionOrder pending = collection("WAIT_CONFIRM", null);
        MallCollectionOrder success = collection("SUCCESS", LATER);
        when(collectionMapper.selectList(any())).thenReturn(List.of(pending)).thenReturn(List.of(success));
        when(deliveryMapper.selectList(any())).thenReturn(List.of());

        StoreWorkbenchModels.TimelineResponse first = service().timeline(order.getOrderNo());
        StoreWorkbenchModels.TimelineResponse second = service().timeline(order.getOrderNo());

        assertEquals("COLLECTION_PENDING", first.getCurrentStep());
        assertEquals("PAID", second.getCurrentStep());
        assertEquals(List.of("VISITED", "CREATED", "PAID"), codes(second));
    }

    @Test
    void directCashOrderTimelineShowsPaymentAndTerminalStates() {
        stubSession();
        MallOrder unpaid = order(1L, "MO1", PayTypeEnum.CASH_ON_PICKUP.getCode(), OrderStatusEnum.UNPAID.getCode());
        MallOrder completed = order(2L, "MO2", PayTypeEnum.CASH_ON_PICKUP.getCode(), OrderStatusEnum.COMPLETED.getCode());
        completed.setFinishTime(LATER);
        MallOrder cancelled = order(3L, "MO3", PayTypeEnum.CASH_ON_PICKUP.getCode(), OrderStatusEnum.CANCELLED.getCode());
        cancelled.setCancelTime(LATER);
        when(orderMapper.selectOne(any())).thenReturn(unpaid, completed, cancelled);

        StoreWorkbenchModels.TimelineResponse unpaidTimeline = service().timeline("MO1");
        assertEquals("PENDING_PAYMENT", unpaidTimeline.getCurrentStep());
        assertEquals(List.of("PENDING_PAYMENT"), codes(unpaidTimeline));

        StoreWorkbenchModels.TimelineResponse completedTimeline = service().timeline("MO2");
        assertEquals("COMPLETED", completedTimeline.getCurrentStep());
        assertEquals(List.of("PENDING_PAYMENT", "COMPLETED"), codes(completedTimeline));

        StoreWorkbenchModels.TimelineResponse cancelledTimeline = service().timeline("MO3");
        assertEquals("CANCELLED", cancelledTimeline.getCurrentStep());
        assertEquals(List.of("PENDING_PAYMENT", "CANCELLED"), codes(cancelledTimeline));
        assertTrue(cancelledTimeline.getEntries().stream().noneMatch(e -> e.getCode().equals("PENDING_CREDIT")
            || e.getCode().equals("DISBURSING") || e.getCode().equals("REPAYING")));
    }

    @Test
    void installmentTimelineOnlyReturnsReachedStagesForFlowAndLegacyOrders() {
        stubSession();
        MallOrder pendingCredit = flowInstallmentOrder(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderMapper.selectOne(any())).thenReturn(pendingCredit);
        when(purchaseProcessMapper.selectById(any())).thenReturn(process("IN_TRADE", "ACTIVE", null));
        StoreWorkbenchModels.TimelineResponse pending = service().timeline(pendingCredit.getOrderNo());
        assertEquals("CREATED", pending.getCurrentStep());
        assertEquals(List.of("PENDING_CREDIT"), codes(pending));

        MallOrder loanRejected = flowInstallmentOrder(OrderStatusEnum.LOAN_REJECTED.getCode());
        loanRejected.setDeliverTime(LATER);
        when(orderMapper.selectOne(any())).thenReturn(loanRejected);
        when(purchaseProcessMapper.selectById(any())).thenReturn(process("EXCEPTION", "ACTIVE", "DELIVERED_LOAN_REJECTED"));
        StoreWorkbenchModels.TimelineResponse rejected = service().timeline(loanRejected.getOrderNo());
        assertEquals("EXCEPTION", rejected.getCurrentStep());
        assertEquals(List.of("PENDING_CREDIT", "CREDIT_APPROVED", "DISBURSING", "LOAN_REJECTED"), codes(rejected));
        assertTrue(rejected.getEntries().stream().noneMatch(e -> e.getCode().equals("REPAYING")));

        MallOrder legacyRejected = order(5L, "MO5", PayTypeEnum.INSTALLMENT.getCode(),
            OrderStatusEnum.CREDIT_REJECTED.getCode());
        legacyRejected.setUpdateTime(LATER);
        when(orderMapper.selectOne(any())).thenReturn(legacyRejected);
        StoreWorkbenchModels.TimelineResponse legacy = service().timeline("MO5");
        assertEquals("REJECTED", legacy.getCurrentStep());
        assertEquals(List.of("PENDING_CREDIT", "CREDIT_REJECTED"), codes(legacy));
    }

    @Test
    void timelineRejectsOrderBelongingToAnotherStore() {
        stubSession();
        MallOrder otherStore = order(1L, "MO1", PayTypeEnum.FULL.getCode(), OrderStatusEnum.UNPAID.getCode());
        otherStore.setStoreId(99L);
        when(orderMapper.selectOne(any())).thenReturn(otherStore);
        assertThrows(ServiceException.class, () -> service().timeline("MO1"));
    }

    @Test
    void assistedFullOrderTimelineProjectsCollectionAndPickupFactsWithoutCreditNodes() {
        stubSession();
        MallOrder order = order(1L, "MS-FULL-1", PayTypeEnum.FULL.getCode(), OrderStatusEnum.UNPAID.getCode());
        order.setSource("STORE_ASSISTED");
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(collectionMapper.selectList(any())).thenReturn(List.of());
        StoreWorkbenchModels.TimelineResponse unpaid = service().timeline("MS-FULL-1");
        assertEquals("PENDING_PAYMENT", unpaid.getCurrentStep());
        assertEquals(List.of("PUSHED", "PENDING_PAYMENT", "COLLECTION_PENDING", "PAID", "PICKUP_COMPLETED"),
            codes(unpaid));
        assertFalse(unpaid.getEntries().stream().anyMatch(entry -> Set.of("PROFILE_SUBMITTED", "IDENTITY_VERIFIED",
            "RISK_PASSED", "PLAN_SELECTED", "CONTRACT_SIGNED", "READY_PICKUP").contains(entry.getCode())));

        MallCollectionOrder pending = collection("WAIT_CONFIRM", null);
        pending.setCreateTime(LATER);
        when(collectionMapper.selectList(any())).thenReturn(List.of(pending));
        StoreWorkbenchModels.TimelineResponse pendingTimeline = service().timeline("MS-FULL-1");
        assertEquals("COLLECTION_PENDING", pendingTimeline.getCurrentStep());
        assertEquals(30, pendingTimeline.getCurrentRank());

        MallCollectionOrder success = collection("SUCCESS", LATER);
        success.setPaidAt(LATER);
        when(collectionMapper.selectList(any())).thenReturn(List.of(success));
        StoreWorkbenchModels.TimelineResponse paidTimeline = service().timeline("MS-FULL-1");
        assertEquals("PAID", paidTimeline.getCurrentStep());
        assertEquals(40, paidTimeline.getCurrentRank());

        order.setStatus(OrderStatusEnum.COMPLETED.getCode());
        order.setDeliverTime(LATER);
        StoreWorkbenchModels.TimelineResponse completed = service().timeline("MS-FULL-1");
        assertEquals("PICKUP_COMPLETED", completed.getCurrentStep());
        assertTrue(completed.getEntries().stream()
            .anyMatch(entry -> "PICKUP_COMPLETED".equals(entry.getCode()) && entry.isReached()));
        assertFalse(completed.getEntries().stream().anyMatch(entry -> "RISK_PASSED".equals(entry.getCode())
            || "CONTRACT_SIGNED".equals(entry.getCode()) || "PLAN_SELECTED".equals(entry.getCode())));

        order.setStatus(OrderStatusEnum.CANCELLED.getCode());
        order.setCancelTime(LATER);
        StoreWorkbenchModels.TimelineResponse cancelled = service().timeline("MS-FULL-1");
        assertEquals("CANCELLED", cancelled.getCurrentStep());
        assertEquals("CANCELLED", cancelled.getEntries().getLast().getCode());
    }

    @Test
    void sameStoreRequestReplaysFirstOrderWithoutSecondCreditOrStockSideEffect() {
        StoreOrderRequestMapper requests = mock(StoreOrderRequestMapper.class);
        AppOrderServiceImpl app = mock(AppOrderServiceImpl.class);
        StoreAuditService audit = mock(StoreAuditService.class);
        AtomicReference<com.folypay.mall.store.domain.StoreOrderRequest> saved = new AtomicReference<>();
        when(accessService.require("store:order:create")).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        when(requests.selectOne(any())).thenAnswer(invocation -> saved.get());
        when(requests.insert(any(com.folypay.mall.store.domain.StoreOrderRequest.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MS-ONE");
        order.setStoreId(2L);
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(app.createForStore(any(), eq(10L), eq("R1"))).thenReturn(1L);
        StoreOrderService service = new StoreOrderService(accessService, requests, orderMapper, purchaseProcessMapper,
            orderItemMapper, collectionMapper, deliveryMapper, mallOrderService, app, audit,
            new StoreWorkbenchProperties(), List.of());
        StoreWorkbenchModels.OrderCreateRequest request = new StoreWorkbenchModels.OrderCreateRequest();
        request.setRequestId("R1");
        request.setGoodsId(201L);
        request.setQuantity(1);
        request.setCustomerName("Customer");
        request.setCustomerPhone("5550000000");
        request.setDocumentType("INE");
        request.setDocumentNumber("DOC1");
        request.setDownPayment(new BigDecimal("100"));
        request.setInstallmentTerm(12);
        request.setVin("1M8GDM9AXKP042788");

        assertEquals("MS-ONE", service.createOrder(request).getOrderNo());
        assertEquals("MS-ONE", service.createOrder(request).getOrderNo());
        verify(app, times(1)).createForStore(any(), eq(10L), eq("R1"));
        request.setCustomerName("Changed");
        assertThrows(ServiceException.class, () -> service.createOrder(request));
        verify(app, times(1)).createForStore(any(), eq(10L), eq("R1"));
    }

    private StoreOrderService service() {
        return new StoreOrderService(accessService, requestMapper, orderMapper, purchaseProcessMapper,
            orderItemMapper, collectionMapper, deliveryMapper, mallOrderService, appOrderService, auditService,
            new StoreWorkbenchProperties(), List.of());
    }

    private void stubSession() {
        lenient().when(accessService.require(any())).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
    }

    private MallOrder order(Long orderId, String orderNo, String payType, String status) {
        MallOrder order = new MallOrder();
        order.setOrderId(orderId);
        order.setOrderNo(orderNo);
        order.setStoreId(2L);
        order.setPayType(payType);
        order.setStatus(status);
        order.setContactName("Ana");
        order.setContactPhone("5551234567");
        order.setCreateTime(CREATED_AT);
        return order;
    }

    private MallOrder flowFullOrder(String status) {
        MallOrder order = order(1L, "MP1", PayTypeEnum.FULL.getCode(), status);
        order.setPurchaseProcessId(9L);
        return order;
    }

    private MallOrder flowInstallmentOrder(String status) {
        MallOrder order = order(1L, "MP1", PayTypeEnum.INSTALLMENT.getCode(), status);
        order.setPurchaseProcessId(9L);
        return order;
    }

    private MallPurchaseProcess process(String stage, String lifecycle, String exceptionCode) {
        MallPurchaseProcess process = new MallPurchaseProcess();
        process.setProcessId(9L);
        process.setProcessNo("PP1");
        process.setVisitId(11L);
        process.setArrivedAt(ARRIVED_AT);
        process.setCurrentStage(stage);
        process.setLifecycleStatus(lifecycle);
        process.setExceptionCode(exceptionCode);
        return process;
    }

    private MallCollectionOrder collection(String status, LocalDateTime confirmedAt) {
        MallCollectionOrder collection = new MallCollectionOrder();
        collection.setCollectionId(1L);
        collection.setOrderId(1L);
        collection.setStatus(status);
        collection.setRegisteredAt(ARRIVED_AT);
        collection.setConfirmedAt(confirmedAt);
        collection.setCreateTime(CREATED_AT);
        return collection;
    }

    private MallOrderDelivery delivery(String status, LocalDateTime confirmedAt) {
        MallOrderDelivery delivery = new MallOrderDelivery();
        delivery.setDeliveryId(1L);
        delivery.setOrderId(1L);
        delivery.setStatus(status);
        delivery.setRegisteredAt(LATER);
        delivery.setConfirmedAt(confirmedAt);
        return delivery;
    }

    private MallOrderItem item(Long orderId, String zh, String es, String en, int quantity) {
        MallOrderItem item = new MallOrderItem();
        item.setOrderId(orderId);
        item.setGoodsNameZh(zh);
        item.setGoodsNameEs(es);
        item.setGoodsNameEn(en);
        item.setQuantity(quantity);
        return item;
    }

    private StoreWorkbenchModels.TimelineResponse fullTimeline(MallOrder order, MallPurchaseProcess process,
                                                               List<MallCollectionOrder> collections,
                                                               List<MallOrderDelivery> deliveries) {
        stubSession();
        lenient().when(orderMapper.selectOne(any())).thenReturn(order);
        lenient().when(purchaseProcessMapper.selectById(any())).thenReturn(process);
        lenient().when(collectionMapper.selectList(any())).thenReturn(collections);
        lenient().when(deliveryMapper.selectList(any())).thenReturn(deliveries);
        return service().timeline(order.getOrderNo());
    }

    private List<String> codes(StoreWorkbenchModels.TimelineResponse response) {
        return response.getEntries().stream().map(StoreWorkbenchModels.TimelineEntry::getCode).toList();
    }
}
