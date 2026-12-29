package com.folypay.mall.store;

import com.folypay.common.core.exception.ServiceException;
import com.baomidou.lock.LockInfo;
import com.baomidou.lock.LockTemplate;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.service.impl.AppOrderServiceImpl;
import com.folypay.mall.store.domain.StoreOrderRequest;
import com.folypay.mall.store.mapper.StoreOrderRequestMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreAuditService;
import com.folypay.mall.store.service.StoreOrderService;
import com.folypay.mall.store.service.StorePhoneNormalizer;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import com.folypay.mall.store.service.StoreWorkbenchProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreAssistedOrderServiceTest {
    @Mock private StoreAccessService accessService;
    @Mock private StoreOrderRequestMapper requestMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private MallPurchaseProcessMapper purchaseProcessMapper;
    @Mock private MallOrderItemMapper orderItemMapper;
    @Mock private MallCollectionOrderMapper collectionMapper;
    @Mock private MallOrderDeliveryMapper deliveryMapper;
    @Mock private IMallOrderService mallOrderService;
    @Mock private AppOrderServiceImpl appOrderService;
    @Mock private StoreAuditService auditService;
    @Mock private MallCreditService mallCreditService;

    private StoreWorkbenchProperties properties;
    private StoreOrderService service;

    @BeforeEach
    void setUp() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
            com.folypay.mall.domain.MallOrder.class);
        properties = new StoreWorkbenchProperties();
        service = service(properties);
        lenient().when(accessService.require(any())).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        ReflectionTestUtils.setField(service, "mallCreditService", mallCreditService);
    }

    @Test
    void lightweightCreateSavesAssistedOrderWithoutLegacyFieldsAndReplaysSameRequest() {
        AtomicReference<StoreOrderRequest> saved = new AtomicReference<>();
        when(requestMapper.selectOne(any())).thenAnswer(invocation -> saved.get());
        when(requestMapper.insert(any(StoreOrderRequest.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(appOrderService.createAssistedForStore(any(), eq(10L), eq("R-ASSISTED"), eq(false))).thenReturn(11L);
        MallOrder order = assistedOrder(11L, "MS-A1");
        order.setPayType(PayTypeEnum.FULL.getCode());
        order.setStatus(OrderStatusEnum.UNPAID.getCode());
        when(orderMapper.selectById(11L)).thenReturn(order);

        StoreWorkbenchModels.OrderCreateRequest request = lightweightRequest("R-ASSISTED", "FULL");
        StoreWorkbenchModels.OrderSummary summary = service.createOrder(request);
        StoreWorkbenchModels.OrderSummary replay = service.createOrder(request);

        assertEquals("MS-A1", summary.getOrderNo());
        assertEquals("MS-A1", replay.getOrderNo());
        verify(appOrderService, times(1)).createAssistedForStore(any(), eq(10L), eq("R-ASSISTED"), eq(false));
        verify(appOrderService, never()).createForStore(any(), any(), any());
        ArgumentCaptor<com.folypay.mall.domain.bo.AppOrderCreateBo> boCaptor =
            ArgumentCaptor.forClass(com.folypay.mall.domain.bo.AppOrderCreateBo.class);
        verify(appOrderService).createAssistedForStore(boCaptor.capture(), eq(10L), eq("R-ASSISTED"), eq(false));
        assertEquals("", boCaptor.getValue().getContactName());
        assertEquals("OFFLINE", boCaptor.getValue().getCollectionSource());
        assertEquals(1, boCaptor.getValue().getItems().getFirst().getQuantity());
        assertEquals("STORE_ASSISTED", saved.get().getSource());
        verify(auditService, times(1)).record(any(), eq(11L), eq("R-ASSISTED"), eq("ORDER_CREATE"),
            isNull(), isNull(), any(), isNull(), contains("source=STORE_ASSISTED"));
    }

    @Test
    void lightweightCreateSupportsInstallmentAndRejectsMismatchedOrDuplicateInFlightPhone() {
        StoreWorkbenchModels.OrderCreateRequest request = lightweightRequest("R-INST", "INSTALLMENT");
        request.setCustomerPhoneConfirm("5599999999");
        ServiceException mismatch = assertThrows(ServiceException.class, () -> service.createOrder(request));
        assertEquals("两次输入的客户手机号必须一致", mismatch.getMessage());

        request.setCustomerPhoneConfirm(request.getCustomerPhone());
        when(requestMapper.selectOne(any())).thenReturn(null);
        when(orderMapper.selectCount(any())).thenReturn(1L);
        ServiceException inFlight = assertThrows(ServiceException.class, () -> service.createOrder(request));
        assertEquals("该手机号已有在途代客订单，请先完成或取消后再下单", inFlight.getMessage());
        verify(appOrderService, never()).createAssistedForStore(any(), any(), any(), anyBoolean());

        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(appOrderService.createAssistedForStore(any(), eq(10L), eq("R-INST"), eq(true))).thenReturn(12L);
        MallOrder order = assistedOrder(12L, "MS-A2");
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderMapper.selectById(12L)).thenReturn(order);
        assertEquals("MS-A2", service.createOrder(request).getOrderNo());
        verify(appOrderService).createAssistedForStore(any(), eq(10L), eq("R-INST"), eq(true));
    }

    @Test
    void assistedCreateHoldsPhoneLockAcrossTransactionCommitAndReleasesAfter() {
        LockTemplate lockTemplate = mock(LockTemplate.class);
        LockInfo lockInfo = mock(LockInfo.class);
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        ReflectionTestUtils.setField(service, "lockTemplate", lockTemplate);
        ReflectionTestUtils.setField(service, "transactionManager", transactionManager);
        StorePhoneNormalizer.PhoneIdentity phone = StorePhoneNormalizer.normalize("5512345678");
        when(lockTemplate.lock("store:assisted:phone:" + phone.hash(), -1L, -1L)).thenReturn(lockInfo);
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(new SimpleTransactionStatus());
        when(requestMapper.selectOne(any())).thenReturn(null);
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(appOrderService.createAssistedForStore(any(), eq(10L), eq("R-LOCK"), eq(false))).thenReturn(11L);
        MallOrder order = assistedOrder(11L, "MS-LOCK");
        order.setPayType(PayTypeEnum.FULL.getCode());
        order.setStatus(OrderStatusEnum.UNPAID.getCode());
        when(orderMapper.selectById(11L)).thenReturn(order);

        assertEquals("MS-LOCK", service.createOrder(lightweightRequest("R-LOCK", "FULL")).getOrderNo());

        InOrder inOrder = inOrder(lockTemplate, transactionManager, appOrderService);
        inOrder.verify(lockTemplate).lock("store:assisted:phone:" + phone.hash(), -1L, -1L);
        inOrder.verify(transactionManager).getTransaction(any(TransactionDefinition.class));
        inOrder.verify(appOrderService).createAssistedForStore(any(), eq(10L), eq("R-LOCK"), eq(false));
        inOrder.verify(transactionManager).commit(any());
        inOrder.verify(lockTemplate).releaseLock(lockInfo);
    }

    @Test
    void assistedCreateRejectsWhenPhoneLockUnavailableAndReleasesOnInFlightFailure() {
        LockTemplate lockTemplate = mock(LockTemplate.class);
        ReflectionTestUtils.setField(service, "lockTemplate", lockTemplate);
        StorePhoneNormalizer.PhoneIdentity phone = StorePhoneNormalizer.normalize("5512345678");
        when(lockTemplate.lock("store:assisted:phone:" + phone.hash(), -1L, -1L)).thenReturn(null);

        ServiceException busy = assertThrows(ServiceException.class,
            () -> service.createOrder(lightweightRequest("R-BUSY", "FULL")));
        assertEquals("业务处理中，请稍后再试...", busy.getMessage());
        verify(appOrderService, never()).createAssistedForStore(any(), any(), any(), anyBoolean());

        LockInfo lockInfo = mock(LockInfo.class);
        when(lockTemplate.lock("store:assisted:phone:" + phone.hash(), -1L, -1L)).thenReturn(lockInfo);
        when(requestMapper.selectOne(any())).thenReturn(null);
        when(orderMapper.selectCount(any())).thenReturn(1L);

        assertThrows(ServiceException.class, () -> service.createOrder(lightweightRequest("R-WAIT", "FULL")));
        verify(lockTemplate).releaseLock(lockInfo);
    }

    @Test
    void disabledAssistedFlagKeepsLegacyRequiredFieldValidation() {
        properties.setAssistedOrderEnabled(false);
        StoreWorkbenchModels.OrderCreateRequest request = lightweightRequest("R-LEGACY", "FULL");

        ServiceException error = assertThrows(ServiceException.class, () -> service.createOrder(request));

        assertEquals("代客下单要素不完整或VIN不是有效17位编码", error.getMessage());
        verify(appOrderService, never()).createAssistedForStore(any(), any(), any(), anyBoolean());
    }

    @Test
    void assistedTimelineDerivesEightNodesFromCreditAndDeliveryFacts() {
        MallOrder order = assistedOrder(1L, "MS-T1");
        order.setUserId(7L);
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(mallOrderService.reconcileSettlement(order)).thenReturn(false);

        StoreWorkbenchModels.TimelineResponse pushed = service.timeline("MS-T1");
        assertEquals(8, pushed.getEntries().size());
        assertEquals("PUSHED", pushed.getCurrentStep());
        assertEquals(List.of("PUSHED"), reachedCodes(pushed));

        RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
        state.setLatestVersion(2);
        state.setSubmittedTime(LocalDateTime.of(2026, 12, 20, 10, 5));
        state.setRiskFinal(true);
        state.setRiskResult("PASS");
        state.setRiskProcessStatus("SUCCESS");
        state.setRiskPassedTime(LocalDateTime.of(2026, 12, 20, 10, 10));
        state.setOfferId(21L);
        state.setOfferTime(LocalDateTime.of(2026, 12, 20, 10, 15));
        state.setSigned(true);
        state.setSignedTime(LocalDateTime.of(2026, 12, 20, 10, 20));
        when(mallCreditService.getCreditGrantState("MS-T1", 7L)).thenReturn(state);
        StoreWorkbenchModels.TimelineResponse offerOnly = service.timeline("MS-T1");
        assertFalse(reachedCodes(offerOnly).contains("PLAN_SELECTED"));

        order.setInstallmentTerm(12);
        order.setInstallmentAmount(new BigDecimal("8000"));
        StoreWorkbenchModels.TimelineResponse ready = service.timeline("MS-T1");
        assertEquals("READY_PICKUP", ready.getCurrentStep());
        assertEquals(List.of("PUSHED", "PROFILE_SUBMITTED", "IDENTITY_VERIFIED", "RISK_PASSED",
            "PLAN_SELECTED", "CONTRACT_SIGNED", "READY_PICKUP"), reachedCodes(ready));

        order.setStatus(OrderStatusEnum.DISBURSING.getCode());
        order.setDeliverTime(LocalDateTime.of(2026, 12, 20, 11, 0));
        StoreWorkbenchModels.TimelineResponse delivered = service.timeline("MS-T1");
        assertEquals("PICKUP_COMPLETED", delivered.getCurrentStep());
        assertEquals(80, delivered.getCurrentRank());
        assertTrue(reachedCodes(delivered).contains("PICKUP_COMPLETED"));
        assertTrue(reachedCodes(delivered).contains("READY_PICKUP"));

        order.setStatus(OrderStatusEnum.CANCELLED.getCode());
        order.setCancelTime(LocalDateTime.of(2026, 12, 20, 12, 0));
        StoreWorkbenchModels.TimelineResponse cancelled = service.timeline("MS-T1");
        assertEquals("CANCELLED", cancelled.getCurrentStep());
        assertEquals("CANCELLED", cancelled.getEntries().getLast().getCode());
    }

    @Test
    void assistedTimelineUsesAbsoluteEpochForMixedMallAndCreditEventTimes() {
        MallOrder order = assistedOrder(1L, "MS-TZ");
        order.setUserId(7L);
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        order.setCreateTime(LocalDateTime.of(2026, 12, 28, 2, 30, 19));
        order.setInstallmentTerm(12);
        order.setInstallmentAmount(new BigDecimal("8000"));
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(mallOrderService.reconcileSettlement(order)).thenReturn(false);

        RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
        state.setLatestVersion(2);
        state.setSubmittedTime(LocalDateTime.of(2026, 12, 28, 10, 6, 37));
        state.setSubmittedAt(OffsetDateTime.parse("2026-12-28T10:06:37Z"));
        state.setRiskFinal(true);
        state.setRiskResult("PASS");
        state.setRiskProcessStatus("SUCCESS");
        state.setRiskPassedTime(LocalDateTime.of(2026, 12, 28, 10, 7, 11));
        state.setRiskPassedAt(OffsetDateTime.parse("2026-12-28T10:07:11Z"));
        state.setOfferTime(LocalDateTime.of(2026, 12, 28, 4, 9, 38));
        state.setOfferAt(OffsetDateTime.parse("2026-12-28T04:09:38-06:00"));
        state.setSigned(true);
        state.setSignedTime(LocalDateTime.of(2026, 12, 28, 10, 10, 58));
        state.setSignedAt(OffsetDateTime.parse("2026-12-28T10:10:58Z"));
        when(mallCreditService.getCreditGrantState("MS-TZ", 7L)).thenReturn(state);

        StoreWorkbenchModels.TimelineResponse timeline = service.timeline("MS-TZ");

        assertEquals(Instant.parse("2026-12-28T08:30:19Z").toEpochMilli(), entry(timeline, "PUSHED").getOccurredAtEpochMs());
        assertEquals(Instant.parse("2026-12-28T10:06:37Z").toEpochMilli(),
            entry(timeline, "PROFILE_SUBMITTED").getOccurredAtEpochMs());
        assertEquals(Instant.parse("2026-12-28T10:07:11Z").toEpochMilli(),
            entry(timeline, "RISK_PASSED").getOccurredAtEpochMs());
        assertEquals(Instant.parse("2026-12-28T10:09:38Z").toEpochMilli(),
            entry(timeline, "PLAN_SELECTED").getOccurredAtEpochMs());
        assertEquals(Instant.parse("2026-12-28T10:10:58Z").toEpochMilli(),
            entry(timeline, "CONTRACT_SIGNED").getOccurredAtEpochMs());
        assertEquals(LocalDateTime.of(2026, 12, 28, 4, 6, 37),
            entry(timeline, "PROFILE_SUBMITTED").getOccurredAt());
        assertEquals(LocalDateTime.of(2026, 12, 28, 4, 9, 38),
            entry(timeline, "PLAN_SELECTED").getOccurredAt());
    }

    private StoreWorkbenchModels.TimelineEntry entry(StoreWorkbenchModels.TimelineResponse timeline, String code) {
        return timeline.getEntries().stream().filter(item -> code.equals(item.getCode())).findFirst().orElseThrow();
    }

    @Test
    void overviewCountsAssistedKpisAndIncludesCompletedOrdersByLatestActivity() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("America/Mexico_City"));
        MallOrder pending = assistedOrder(1L, "MS-1");
        pending.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        pending.setContactName("Ana López");
        pending.setCreateTime(now);
        pending.setUpdateTime(now.minusHours(2));
        MallOrder ready = assistedOrder(2L, "MS-2");
        ready.setPayType(PayTypeEnum.FULL.getCode());
        ready.setStatus(OrderStatusEnum.UNPAID.getCode());
        ready.setCreateTime(now.minusDays(2));
        ready.setUpdateTime(now);
        MallOrder delivered = assistedOrder(3L, "MS-3");
        delivered.setStatus(OrderStatusEnum.COMPLETED.getCode());
        delivered.setCreateTime(now.minusDays(40));
        delivered.setDeliverTime(now.withDayOfMonth(1));
        MallOrder legacy = new MallOrder();
        legacy.setOrderId(4L);
        legacy.setOrderNo("MP-LEGACY");
        legacy.setSource("STORE_PC");
        legacy.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderMapper.selectList(any())).thenReturn(List.of(pending, ready, delivered, legacy));
        when(orderItemMapper.selectList(any())).thenReturn(List.of());

        StoreWorkbenchModels.Overview overview = service.overview();

        assertEquals(4, overview.getTotalOrders());
        assertEquals(2, overview.getPendingCredit());
        assertEquals(1, overview.getTodayAssistedOrders());
        assertEquals(1, overview.getPendingCustomerAction());
        assertEquals(1, overview.getReadyForPickup());
        assertEquals(1, overview.getDeliveredThisMonth());
        assertEquals(3, overview.getInProgressOrders().size());
        assertEquals("MS-2", overview.getInProgressOrders().getFirst().getOrderNo());
        assertEquals("MS-1", overview.getInProgressOrders().get(1).getOrderNo());
        assertEquals("Ana López", overview.getInProgressOrders().get(1).getCustomerName());
        assertEquals("MS-3", overview.getInProgressOrders().get(2).getOrderNo());
        assertEquals(OrderStatusEnum.COMPLETED.getCode(), overview.getInProgressOrders().get(2).getStatus());
        assertEquals(now.withDayOfMonth(1), overview.getInProgressOrders().get(2).getUpdatedAt());
        verify(auditService, times(3)).record(any(), any(), isNull(), eq("ORDER_VIEW_SENSITIVE"),
            isNull(), isNull(), any(), isNull(), contains("full customer contact"));
    }

    @Test
    void overviewIncludesCompletedOrdersButExcludesCancelledAndRejectedOrders() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("America/Mexico_City"));
        MallOrder completed = assistedOrder(21L, "MS-DONE");
        completed.setStatus(OrderStatusEnum.COMPLETED.getCode());
        completed.setCreateTime(now.minusHours(2));
        completed.setUpdateTime(now.minusHours(2));
        completed.setFinishTime(now.minusMinutes(5));
        MallOrder cancelled = assistedOrder(22L, "MS-CANCEL");
        cancelled.setStatus(OrderStatusEnum.CANCELLED.getCode());
        cancelled.setCreateTime(now);
        cancelled.setCancelTime(now);
        MallOrder rejected = assistedOrder(23L, "MS-REJECTED");
        rejected.setStatus(OrderStatusEnum.CREDIT_REJECTED.getCode());
        when(orderMapper.selectList(any())).thenReturn(List.of(cancelled, completed, rejected));
        when(orderItemMapper.selectList(any())).thenReturn(List.of());

        StoreWorkbenchModels.Overview overview = service.overview();

        assertEquals(1, overview.getInProgressOrders().size());
        assertEquals("MS-DONE", overview.getInProgressOrders().getFirst().getOrderNo());
        assertEquals(now.minusMinutes(5), overview.getInProgressOrders().getFirst().getUpdatedAt());
    }

    @Test
    void overviewRefreshesCompletedLoanBeforeCountingStatuses() {
        MallOrder stale = assistedOrder(30L, "MS-LOAN-DONE");
        stale.setStatus(OrderStatusEnum.DISBURSING.getCode());
        stale.setLoanRequestId("DELIVERY-30");
        stale.setUpdateTime(LocalDateTime.of(2026, 12, 28, 2, 30));
        MallOrder repaying = assistedOrder(30L, "MS-LOAN-DONE");
        repaying.setStatus(OrderStatusEnum.REPAYING.getCode());
        repaying.setLoanRequestId("DELIVERY-30");
        repaying.setLoanResultMessage("放款成功");
        when(orderMapper.selectList(any())).thenReturn(List.of(stale));
        when(orderMapper.selectById(30L)).thenReturn(repaying);
        when(mallOrderService.reconcileLoan(30L)).thenReturn(true);
        when(orderItemMapper.selectList(any())).thenReturn(List.of());

        StoreWorkbenchModels.Overview overview = service.overview();

        assertEquals(0, overview.getDisbursing());
        assertEquals(1, overview.getRepaying());
        assertEquals(OrderStatusEnum.REPAYING.getCode(), overview.getInProgressOrders().getFirst().getStatus());
        verify(mallOrderService).reconcileLoan(30L);
    }

    @Test
    void orderDetailAndTimelineRefreshCompletedLoanBeforeRendering() {
        MallOrder stale = assistedOrder(31L, "MS-LOAN-DETAIL");
        stale.setStatus(OrderStatusEnum.DISBURSING.getCode());
        stale.setLoanRequestId("DELIVERY-31");
        stale.setUserId(7L);
        MallOrder repaying = assistedOrder(31L, "MS-LOAN-DETAIL");
        repaying.setStatus(OrderStatusEnum.REPAYING.getCode());
        repaying.setLoanRequestId("DELIVERY-31");
        repaying.setLoanResultMessage("放款成功");
        repaying.setUserId(7L);
        when(orderMapper.selectOne(any())).thenReturn(stale);
        when(orderMapper.selectById(31L)).thenReturn(repaying);
        when(mallOrderService.reconcileLoan(31L)).thenReturn(true);
        when(orderItemMapper.selectList(any())).thenReturn(List.of());

        StoreWorkbenchModels.OrderSummary detail = service.getOrder("MS-LOAN-DETAIL");
        StoreWorkbenchModels.TimelineResponse timeline = service.timeline("MS-LOAN-DETAIL");

        assertEquals(OrderStatusEnum.REPAYING.getCode(), detail.getStatus());
        assertEquals(OrderStatusEnum.REPAYING.getCode(), timeline.getCurrentStatus());
        verify(mallOrderService, times(2)).reconcileLoan(31L);
    }

    @Test
    void filteredOrderListReappliesStatusAfterRefreshingCompletedLoan() {
        MallOrder stale = assistedOrder(32L, "MS-LOAN-FILTERED");
        stale.setStatus(OrderStatusEnum.DISBURSING.getCode());
        stale.setLoanRequestId("DELIVERY-32");
        when(orderMapper.selectList(any())).thenReturn(List.of(stale), List.of());
        when(orderMapper.selectById(32L)).thenReturn(new MallOrder());
        when(mallOrderService.reconcileLoan(32L)).thenReturn(true);

        List<StoreWorkbenchModels.OrderSummary> orders = service.listOrders(
            OrderStatusEnum.DISBURSING.getCode(), null, false, null, null, null);

        assertTrue(orders.isEmpty());
        verify(mallOrderService).reconcileLoan(32L);
        verify(orderMapper, times(2)).selectList(any());
    }

    @Test
    void assistedResultExposesClaimLinkAndDownloadWithoutPickupCode() {
        MallOrder order = assistedOrder(1L, "MS-R1");
        order.setPickupCode("789812");
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(mallOrderService.reconcileSettlement(order)).thenReturn(false);

        StoreWorkbenchModels.AssistedResultResponse result = service.assistedResult("MS-R1");

        assertEquals("MS-R1", result.getOrder().getOrderNo());
        assertEquals("https://folypay.example/shop/purchase/credit/MS-R1", result.getClaimUrl());
        assertEquals("https://folypay.example/app", result.getAppDownloadUrl());
        verify(auditService).record(any(), eq(1L), isNull(), eq("ORDER_VIEW_SENSITIVE"), isNull(),
            isNull(), any(), isNull(), contains("full customer contact"));
        assertFalse(tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(result)
            .contains("789812"));
    }

    private StoreOrderService service(StoreWorkbenchProperties props) {
        return new StoreOrderService(accessService, requestMapper, orderMapper, purchaseProcessMapper,
            orderItemMapper, collectionMapper, deliveryMapper, mallOrderService, appOrderService, auditService,
            props, List.of());
    }

    private StoreWorkbenchModels.OrderCreateRequest lightweightRequest(String requestId, String payType) {
        StoreWorkbenchModels.OrderCreateRequest request = new StoreWorkbenchModels.OrderCreateRequest();
        request.setRequestId(requestId);
        request.setGoodsId(201L);
        request.setQuantity(1);
        request.setCustomerPhone("5512345678");
        request.setCustomerPhoneConfirm("5512345678");
        request.setPayType(payType);
        return request;
    }

    private MallOrder assistedOrder(Long id, String orderNo) {
        MallOrder order = new MallOrder();
        order.setOrderId(id);
        order.setOrderNo(orderNo);
        order.setStoreId(2L);
        order.setSource("STORE_ASSISTED");
        order.setClaimStatus("UNCLAIMED");
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        order.setContactName("");
        order.setContactPhone("5512345678");
        order.setTotalAmount(new BigDecimal("10000.00"));
        order.setDownPayment(BigDecimal.ZERO);
        order.setInstallmentAmount(BigDecimal.ZERO);
        order.setInstallmentTerm(0);
        order.setCreateTime(LocalDateTime.of(2026, 12, 20, 9, 0));
        return order;
    }

    private List<String> reachedCodes(StoreWorkbenchModels.TimelineResponse response) {
        return response.getEntries().stream().filter(StoreWorkbenchModels.TimelineEntry::isReached)
            .map(StoreWorkbenchModels.TimelineEntry::getCode).toList();
    }
}
