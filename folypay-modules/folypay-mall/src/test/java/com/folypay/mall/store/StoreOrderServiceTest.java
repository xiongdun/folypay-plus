package com.folypay.mall.store;

import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.impl.AppOrderServiceImpl;
import com.folypay.mall.store.mapper.StoreOrderRequestMapper;
import com.folypay.mall.store.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreOrderServiceTest {
    @Mock private StoreAccessService accessService;
    @Mock private StoreOrderRequestMapper requestMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private AppOrderServiceImpl appOrderService;
    @Mock private StoreAuditService auditService;
    @Mock private com.folypay.mall.service.IMallOrderService mallOrderService;

    @Test
    void timelineIsRebuiltFromLatestServerStateAndNeverMovesBackward() {
        StoreOrderService service = new StoreOrderService(accessService, requestMapper, orderMapper, mallOrderService,
            appOrderService, auditService, new StoreWorkbenchProperties(), List.of());
        when(accessService.require(any())).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setStoreId(2L);
        order.setStatus(OrderStatusEnum.REPAYING.getCode());
        when(orderMapper.selectOne(any())).thenReturn(order);
        StoreWorkbenchModels.TimelineResponse result = service.timeline("MO1");
        assertEquals(40, result.getCurrentRank());
        assertEquals("REPAYING", result.getCurrentStatus());
        assertTrue(result.getEntries().stream().allMatch(StoreWorkbenchModels.TimelineEntry::isReached));
        assertEquals("REPAYING", result.getEntries().getLast().getCode());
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
        StoreOrderService service = new StoreOrderService(accessService, requests, orderMapper, mallOrderService, app,
            audit, new StoreWorkbenchProperties(), List.of());
        StoreWorkbenchModels.OrderCreateRequest request = new StoreWorkbenchModels.OrderCreateRequest();
        request.setRequestId("R1");
        request.setGoodsId(201L);
        request.setQuantity(1);
        request.setCustomerName("Customer");
        request.setCustomerPhone("5550000000");
        request.setDocumentType("INE");
        request.setDocumentNumber("DOC1");
        request.setDownPayment(new java.math.BigDecimal("100"));
        request.setInstallmentTerm(12);
        request.setVin("1M8GDM9AXKP042788");

        assertEquals("MS-ONE", service.createOrder(request).getOrderNo());
        assertEquals("MS-ONE", service.createOrder(request).getOrderNo());
        verify(app, times(1)).createForStore(any(), eq(10L), eq("R1"));
        request.setCustomerName("Changed");
        assertThrows(com.folypay.common.core.exception.ServiceException.class, () -> service.createOrder(request));
        verify(app, times(1)).createForStore(any(), eq(10L), eq("R1"));
    }
}
