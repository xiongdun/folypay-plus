package com.folypay.mall.admin.service;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.controller.MallCollectionOrderOpsController;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.MallCollectionOrderOpsBo;
import com.folypay.mall.domain.vo.MallCollectionOrderOpsDetailVo;
import com.folypay.mall.domain.vo.MallCollectionOrderOpsVo;
import com.folypay.mall.domain.vo.MallOrderItemVo;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallCollectionRefund;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MallCollectionOrderOpsServiceTest {

    @Mock private MallCollectionOrderMapper collectionMapper;
    @Mock private MallCollectionRefundMapper refundMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private MallOrderItemMapper orderItemMapper;
    @Mock private LambdaCrudChainWrapper<MallOrderItem, MallOrderItemVo> itemQuery;
    @Mock private LambdaCrudChainWrapper<MallCollectionRefund, MallCollectionRefund> refundQuery;

    private MallCollectionOrderOpsService service;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
            MallCollectionOrder.class);
        service = new MallCollectionOrderOpsService(collectionMapper, refundMapper, orderMapper, orderItemMapper);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void queryPageReturnsOnlineSuccessAndAppliesAllReadFilters() {
        LocalDateTime begin = LocalDateTime.of(2026, 12, 29, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 30, 0, 0);
        MallCollectionOrder collection = collection("ONLINE", "SUCCESS");
        Page<MallCollectionOrder> page = new Page<>(1, 10);
        page.setRecords(List.of(collection));
        page.setTotal(1);
        when(collectionMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(page);
        MallOrder order = new MallOrder();
        order.setOrderId(501L);
        order.setOrderNo(collection.getOrderNo());
        order.setStatus("COMPLETED");
        order.setPayType("FULL");
        when(orderMapper.selectBatchIds(List.of(501L))).thenReturn(List.of(order));
        MallCollectionOrderOpsBo bo = new MallCollectionOrderOpsBo();
        bo.setBusinessNo("MSB061");
        bo.setSourceType("ONLINE");
        bo.setChannel("CARD");
        bo.setProvider("MALL_MOCK");
        bo.setStatus("SUCCESS");
        bo.setBeginTime(begin);
        bo.setEndTime(end);

        PageResult<MallCollectionOrderOpsVo> result = service.queryPage(bo, new PageQuery(10, 1));

        assertEquals(1, result.getTotal());
        MallCollectionOrderOpsVo row = result.getRows().iterator().next();
        assertEquals("CO-1", row.getCollectionNo());
        assertEquals("MSB061", row.getOrderNo());
        assertEquals("MALL_MOCK", row.getProvider());
        assertEquals("MOCK-TRADE-1", row.getChannelTradeNo());
        assertEquals("COMPLETED", row.getOrderStatus());
        ArgumentCaptor<LambdaQueryWrapper<MallCollectionOrder>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(collectionMapper).selectPage(any(Page.class), captor.capture());
        assertTrue(captor.getValue().getSqlSegment().contains("create_time DESC"));
        assertTrue(captor.getValue().getSqlSegment().contains("collection_no LIKE"));
        assertTrue(captor.getValue().getParamNameValuePairs().values().containsAll(List.of(
            "ONLINE", "CARD", "MALL_MOCK", "SUCCESS", begin, end, "%MSB061%")));
    }

    @Test
    void queryPageExposesOfflineAndAbnormalAttemptStatusesWithoutChangingThem() {
        for (String status : List.of("PROCESSING", "UNKNOWN", "FAILED", "EXPIRED", "VOID")) {
            MallCollectionOrder collection = collection("OFFLINE", status);
            Page<MallCollectionOrder> page = new Page<>(1, 10);
            page.setRecords(List.of(collection));
            page.setTotal(1);
            doReturn(page).when(collectionMapper).selectPage(any(Page.class), any(Wrapper.class));
            lenient().when(orderMapper.selectBatchIds(any())).thenReturn(List.of());

            MallCollectionOrderOpsVo row = service.queryPage(new MallCollectionOrderOpsBo(), new PageQuery(10, 1))
                .getRows().iterator().next();

            assertEquals("OFFLINE", row.getSourceType());
            assertEquals(status, row.getStatus());
        }
        verify(collectionMapper, never()).update(any(), any());
        verify(collectionMapper, never()).delete(any());
    }

    @Test
    void queryPageReturnsEmptyPageWhenNoCollectionMatches() {
        Page<MallCollectionOrder> page = new Page<>(1, 10);
        page.setRecords(List.of());
        page.setTotal(0);
        when(collectionMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(page);

        PageResult<MallCollectionOrderOpsVo> result = service.queryPage(new MallCollectionOrderOpsBo(), new PageQuery(10, 1));

        assertTrue(result.getRows().isEmpty());
        assertEquals(0, result.getTotal());
        verify(orderMapper, never()).selectBatchIds(any());
    }

    @Test
    void detailReturnsOrderRefundTimelineAndMasksSensitiveContactData() {
        MallCollectionOrder collection = collection("OFFLINE", "SUCCESS");
        collection.setRegisteredByEmployeeId(88L);
        collection.setRegisteredAt(LocalDateTime.of(2026, 12, 29, 7, 0));
        collection.setConfirmedByCustomerId(77L);
        collection.setConfirmedAt(LocalDateTime.of(2026, 12, 29, 7, 1));
        MallOrder order = new MallOrder();
        order.setOrderId(501L);
        order.setOrderNo(collection.getOrderNo());
        order.setStatus("COMPLETED");
        order.setPayType("FULL");
        order.setContactName("Sofía Hernández");
        order.setContactPhone("+525121233333");
        order.setStoreNameZh("波兰科店");
        when(collectionMapper.selectById(1001L)).thenReturn(collection);
        when(orderMapper.selectById(501L)).thenReturn(order);
        when(orderItemMapper.lambda()).thenReturn(itemQuery);
        when(itemQuery.eq(any(), any())).thenReturn(itemQuery);
        when(itemQuery.orderByAsc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(itemQuery);
        MallOrderItem item = new MallOrderItem();
        item.setGoodsId(9L);
        item.setGoodsNameZh("电动滑板车");
        item.setQuantity(1);
        item.setSubtotalAmount(new BigDecimal("2199.00"));
        when(itemQuery.list()).thenReturn(List.of(item));
        when(refundMapper.lambda()).thenReturn(refundQuery);
        when(refundQuery.eq(any(), any())).thenReturn(refundQuery);
        when(refundQuery.orderByDesc(any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class))).thenReturn(refundQuery);
        MallCollectionRefund refund = new MallCollectionRefund();
        refund.setRefundId(2001L);
        refund.setRefundNo("RF-1");
        refund.setAmount(new BigDecimal("100.00"));
        refund.setCurrency("MXN");
        refund.setStatus("SUCCESS");
        refund.setChannelRefundNo("MOCK-RF-1");
        when(refundQuery.list()).thenReturn(List.of(refund));

        MallCollectionOrderOpsDetailVo detail = service.getDetail(1001L);

        assertEquals("S**", detail.getContactName());
        assertEquals("+52****33", detail.getContactPhone());
        assertEquals("电动滑板车", detail.getGoods().getFirst().getGoodsNameZh());
        assertEquals("RF-1", detail.getRefunds().getFirst().getRefundNo());
        assertEquals("MOCK-RF-1", detail.getRefunds().getFirst().getChannelRefundNo());
        assertEquals(88L, detail.getRegisteredByEmployeeId());
        assertEquals(77L, detail.getConfirmedByCustomerId());
        assertDoesNotThrow(() -> MallCollectionOrderOpsDetailVo.class.getDeclaredField("refunds"));
        assertThrows(NoSuchFieldException.class, () -> MallCollectionOrderOpsDetailVo.class.getDeclaredField("evidenceRef"));
    }

    @Test
    void missingCollectionCannotBeRead() {
        when(collectionMapper.selectById(404L)).thenReturn(null);
        ServiceException error = assertThrows(ServiceException.class, () -> service.getDetail(404L));
        assertEquals("商城收款记录不存在", error.getMessage());
    }

    @Test
    void controllerDeclaresIndependentListAndDetailPermissions() throws Exception {
        Method list = MallCollectionOrderOpsController.class.getMethod("list", MallCollectionOrderOpsBo.class, PageQuery.class);
        Method detail = MallCollectionOrderOpsController.class.getMethod("detail", Long.class);
        assertEquals("mall:collection:order:list", list.getAnnotation(SaCheckPermission.class).value()[0]);
        assertEquals("mall:collection:order:query", detail.getAnnotation(SaCheckPermission.class).value()[0]);
    }

    private MallCollectionOrder collection(String sourceType, String status) {
        MallCollectionOrder item = new MallCollectionOrder();
        item.setCollectionId(1001L);
        item.setCollectionNo("CO-1");
        item.setOrderId(501L);
        item.setOrderNo("MSB061");
        item.setSourceType(sourceType);
        item.setChannel("CARD");
        item.setProvider("ONLINE".equals(sourceType) ? "MALL_MOCK" : null);
        item.setAmount(new BigDecimal("2199.00"));
        item.setCurrency("MXN");
        item.setStatus(status);
        item.setChannelTradeNo("MOCK-TRADE-1");
        item.setPaidAt(LocalDateTime.of(2026, 12, 29, 7, 5));
        item.setCreateTime(LocalDateTime.of(2026, 12, 29, 7, 4));
        return item;
    }
}
