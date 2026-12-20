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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoreOrderServiceTest {
    @Mock private StoreAccessService accessService;
    @Mock private StoreOrderRequestMapper requestMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private AppOrderServiceImpl appOrderService;
    @Mock private StoreAuditService auditService;

    @Test
    void timelineIsRebuiltFromLatestServerStateAndNeverMovesBackward() {
        StoreOrderService service = new StoreOrderService(accessService, requestMapper, orderMapper, appOrderService,
            auditService, new StoreWorkbenchProperties(), List.of());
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
}
