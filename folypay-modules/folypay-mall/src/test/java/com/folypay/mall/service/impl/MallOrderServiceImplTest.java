package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.enums.OrderStatusEnum;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 后台订单处理单元测试(完成/取消/状态校验/库存回补)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class MallOrderServiceImplTest {

    @BeforeAll
    static void initTableInfo() {
        // 订单明细查询条件按实体字段解析列名,需要先初始化表元数据
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MallOrderItem.class);
    }

    @Mock
    private MallOrderMapper orderMapper;

    @Mock
    private MallOrderItemMapper orderItemMapper;

    @Mock
    private MallGoodsMapper goodsMapper;

    @Mock
    private LambdaCrudChainWrapper<MallGoods, MallGoodsVo> goodsWrapper;

    @InjectMocks
    private MallOrderServiceImpl orderService;

    private MallOrder order(String status) {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setStatus(status);
        return order;
    }

    @Test
    void testComplete_UnpaidOrder_BecomesCompletedWithFinishTime() {
        when(orderMapper.selectById(1L)).thenReturn(order(OrderStatusEnum.UNPAID.getCode()));
        when(orderMapper.updateById(any(MallOrder.class))).thenReturn(1);

        assertTrue(orderService.complete(1L));

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).updateById(captor.capture());
        assertEquals(OrderStatusEnum.COMPLETED.getCode(), captor.getValue().getStatus());
        assertNotNull(captor.getValue().getFinishTime());
        // 完成订单不涉及库存回补
        verify(goodsMapper, never()).lambda();
    }

    @Test
    void testComplete_WhenNotUnpaid_ThenReject() {
        when(orderMapper.selectById(1L)).thenReturn(order(OrderStatusEnum.CANCELLED.getCode()));

        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.complete(1L));
        assertTrue(ex.getMessage().contains("不允许"));
        verify(orderMapper, never()).updateById(any(MallOrder.class));
    }

    @Test
    void testComplete_WhenOrderMissing_ThenReject() {
        when(orderMapper.selectById(1L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.complete(1L));
        assertEquals("订单不存在", ex.getMessage());
    }

    @Test
    void testCancel_UnpaidOrder_CancelledByAdminAndStockRestored() {
        when(orderMapper.selectById(1L)).thenReturn(order(OrderStatusEnum.UNPAID.getCode()));
        when(orderMapper.updateById(any(MallOrder.class))).thenReturn(1);
        MallOrderItem item = new MallOrderItem();
        item.setGoodsId(1L);
        item.setQuantity(2);
        when(orderItemMapper.selectList(any(Wrapper.class))).thenReturn(List.of(item));
        when(goodsMapper.lambda()).thenReturn(goodsWrapper);
        when(goodsWrapper.setIncrBy(anyBoolean(), any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.eq(any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.update()).thenReturn(true);

        assertTrue(orderService.cancel(1L, "门店缺货"));

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).updateById(captor.capture());
        assertEquals(OrderStatusEnum.CANCELLED.getCode(), captor.getValue().getStatus());
        assertEquals("ADMIN", captor.getValue().getCancelBy());
        assertEquals("门店缺货", captor.getValue().getCancelReason());
        assertNotNull(captor.getValue().getCancelTime());
        // 取消后把订单占用的库存加回
        verify(goodsWrapper).setIncrBy(eq(true), any(), eq(2));
        verify(goodsWrapper).update();
    }

    @Test
    void testCancel_WhenAlreadyCancelled_ThenReject() {
        when(orderMapper.selectById(1L)).thenReturn(order(OrderStatusEnum.CANCELLED.getCode()));

        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.cancel(1L, null));
        assertTrue(ex.getMessage().contains("不允许"));
        verify(orderMapper, never()).updateById(any(MallOrder.class));
        verify(orderItemMapper, never()).selectList(any(Wrapper.class));
    }

    @Test
    void testDeductStock_UsesConditionalDecrement() {
        when(goodsMapper.lambda()).thenReturn(goodsWrapper);
        when(goodsWrapper.setDecrBy(anyBoolean(), any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.eq(any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.ge(any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.update()).thenReturn(true);

        assertTrue(orderService.deductStock(1L, 2));
        verify(goodsWrapper).setDecrBy(eq(true), any(), eq(2));
        verify(goodsWrapper).ge(any(), eq(2));
    }

    @Test
    void testDeductStock_WhenRowsNotUpdated_ThenFalse() {
        when(goodsMapper.lambda()).thenReturn(goodsWrapper);
        when(goodsWrapper.setDecrBy(anyBoolean(), any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.eq(any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.ge(any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.update()).thenReturn(false);

        assertFalse(orderService.deductStock(1L, 5));
    }

}
