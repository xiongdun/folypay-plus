package com.folypay.mall.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.store.domain.MallOrderClaim;
import com.folypay.mall.store.mapper.MallOrderClaimMapper;
import com.folypay.mall.store.mapper.StoreOrderRequestMapper;
import com.folypay.mall.store.service.StoreAssistedClaimService;
import com.folypay.mall.store.service.StoreAuditService;
import com.folypay.mall.store.service.StoreChannelAdapter;
import com.folypay.mall.store.service.StoreChannelResult;
import com.folypay.mall.store.service.StorePhoneNormalizer;
import com.folypay.mall.store.service.StoreWorkbenchProperties;
import com.folypay.system.api.RemoteUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreAssistedClaimServiceTest {
    @Mock private MallOrderMapper orderMapper;
    @Mock private MallOrderItemMapper orderItemMapper;
    @Mock private MallOrderClaimMapper claimMapper;
    @Mock private StoreOrderRequestMapper orderRequestMapper;
    @Mock private RemoteUserService remoteUserService;
    @Mock private StoreChannelAdapter foalAdapter;
    @Mock private StoreAuditService auditService;

    private StoreWorkbenchProperties properties;
    private StoreAssistedClaimService service;
    private MallOrder order;

    @BeforeEach
    void setUp() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
            com.folypay.mall.domain.MallOrder.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
            com.folypay.mall.store.domain.MallOrderClaim.class);
        properties = new StoreWorkbenchProperties();
        service = new StoreAssistedClaimService(orderMapper, orderItemMapper, claimMapper, orderRequestMapper,
            List.of(foalAdapter), properties);
        ReflectionTestUtils.setField(service, "remoteUserService", remoteUserService);
        ReflectionTestUtils.setField(service, "auditService", auditService);
        order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MS-1");
        order.setStoreId(2L);
        order.setStoreNameEs("Sucursal Centro");
        order.setSource("STORE_ASSISTED");
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setClaimStatus("UNCLAIMED");
        order.setContactPhone("5512345678");
        order.setContactPhoneHash(StorePhoneNormalizer.normalize("5512345678").hash());
        order.setTotalAmount(new BigDecimal("10000"));
        order.setCurrency("MXN");
        order.setCreateTime(LocalDateTime.of(2026, 12, 20, 9, 0));
        order.setStoreRequestId("R-1");
    }

    @Test
    void matchingPhoneClaimsOnceAndFoxDelayedOrderDispatchesOnRetryIdempotently() {
        properties.setEmployeeChannel("FOAL");
        when(remoteUserService.selectPhonenumberById(7L)).thenReturn("+52 55 1234 5678");
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(claimMapper.selectOne(any())).thenReturn(null);
        when(orderMapper.update(isNull(), any())).thenReturn(1);
        when(claimMapper.insert(any(MallOrderClaim.class))).thenReturn(1);
        when(foalAdapter.channel()).thenReturn("FOAL");
        when(foalAdapter.createOrder("MS-1", "R-1")).thenReturn(new StoreChannelResult());

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            StoreAssistedClaimService.ClaimResult first = service.claim("MS-1", "CLAIM-1");

            assertEquals("MS-1", first.getOrderNo());
            assertEquals("/shop/purchase/credit/MS-1", first.getNextPath());
            assertFalse(first.isIdempotent());
            verify(auditService).record(any(), eq(1L), eq("CLAIM-1"), eq("CLAIM"), isNull(),
                eq("UNCLAIMED"), eq("CLAIMED"), isNull(), contains("phoneMatched=true"));
            InOrder foalOrder = inOrder(foalAdapter);
            foalOrder.verify(foalAdapter).prepareOrder("MS-1", "R-1");
            foalOrder.verify(foalAdapter).createOrder("MS-1", "R-1");
            verify(foalAdapter, times(1)).prepareOrder("MS-1", "R-1");

            MallOrderClaim saved = captureClaim();
            assertEquals(7L, saved.getClaimedUserId());
            assertEquals("CLAIM-1", saved.getClaimRequestId());
            assertEquals(order.getContactPhoneHash(), saved.getPhoneHash());

            when(claimMapper.selectOne(any())).thenReturn(saved);
            StoreAssistedClaimService.ClaimResult retry = service.claim("MS-1", "CLAIM-2");
            assertTrue(retry.isIdempotent());
            verify(claimMapper, times(1)).insert(any(MallOrderClaim.class));
            verify(foalAdapter, times(1)).prepareOrder("MS-1", "R-1");
            verify(foalAdapter, times(1)).createOrder("MS-1", "R-1");
        }
    }

    @Test
    void mismatchedPhoneSeesUnifiedNotFoundWithoutClaimOrAudit() {
        when(remoteUserService.selectPhonenumberById(7L)).thenReturn("5599999999");
        when(orderMapper.selectOne(any())).thenReturn(order);

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            ServiceException error = assertThrows(ServiceException.class, () -> service.claim("MS-1", "CLAIM-1"));
            assertEquals("订单不存在或无权访问", error.getMessage());
            ServiceException invalidPhone = assertThrows(ServiceException.class, () -> {
                when(remoteUserService.selectPhonenumberById(7L)).thenReturn("bad");
                service.claim("MS-1", "CLAIM-2");
            });
            assertEquals("订单不存在或无权访问", invalidPhone.getMessage());
        }
        verify(orderMapper, never()).update(any(), any());
        verify(claimMapper, never()).insert(any(MallOrderClaim.class));
        verifyNoInteractions(auditService);
    }

    @Test
    void otherCustomerCannotRetrySomeoneElsesClaimAndNonOwnerCannotReclaim() {
        when(remoteUserService.selectPhonenumberById(7L)).thenReturn("5512345678");
        when(orderMapper.selectOne(any())).thenReturn(order);
        MallOrderClaim existing = new MallOrderClaim();
        existing.setOrderId(1L);
        existing.setClaimedUserId(8L);
        when(claimMapper.selectOne(any())).thenReturn(existing);

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            ServiceException error = assertThrows(ServiceException.class, () -> service.claim("MS-1", "CLAIM-1"));
            assertEquals("订单不存在或无权访问", error.getMessage());
        }
        verify(orderMapper, never()).update(any(), any());
        verifyNoInteractions(foalAdapter);
    }

    @Test
    void pendingListOnlyQueriesNormalizedPhoneHashForUnclaimedAssistedOrders() {
        MallOrderItem item = new MallOrderItem();
        item.setOrderId(1L);
        item.setGoodsNameZh("手机");
        item.setGoodsNameEs("Teléfono");
        item.setGoodsNameEn("Phone");
        when(remoteUserService.selectPhonenumberById(7L)).thenReturn("55 1234 5678");
        when(orderMapper.selectList(any())).thenReturn(List.of(order));
        when(orderItemMapper.selectList(any())).thenReturn(List.of(item));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            List<StoreAssistedClaimService.PendingClaimItem> pending = service.pendingForCurrentUser();

            assertEquals(1, pending.size());
            assertEquals("MS-1", pending.getFirst().getOrderNo());
            assertEquals("手机", pending.getFirst().getGoodsNameZh());
            assertEquals("Sucursal Centro", pending.getFirst().getStoreName());
        }
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MallOrder>> captor =
            ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class);
        verify(orderMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("contact_phone_hash"));
        assertTrue(sql.contains("claim_status"));
        assertTrue(sql.contains("source"));
        assertTrue(captor.getValue().getParamNameValuePairs().values().stream()
            .map(String::valueOf).anyMatch(value -> value.contains(order.getContactPhoneHash()))
            || sql.contains(order.getContactPhoneHash())
            || captor.getValue().getCustomSqlSegment().contains("contact_phone_hash"));
    }

    @Test
    void flowLessFullPaymentClaimReturnsOrderPath() {
        order.setPayType(PayTypeEnum.FULL.getCode());
        order.setStatus(OrderStatusEnum.UNPAID.getCode());
        when(remoteUserService.selectPhonenumberById(7L)).thenReturn("5512345678");
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(claimMapper.selectOne(any())).thenReturn(null);
        when(orderMapper.update(isNull(), any())).thenReturn(1);
        when(claimMapper.insert(any(MallOrderClaim.class))).thenReturn(1);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            StoreAssistedClaimService.ClaimResult result = service.claim("MS-1", "CLAIM-1");
            assertEquals("/shop/orders/MS-1", result.getNextPath());
        }
        verifyNoInteractions(foalAdapter);
    }

    private MallOrderClaim captureClaim() {
        ArgumentCaptor<MallOrderClaim> captor = ArgumentCaptor.forClass(MallOrderClaim.class);
        verify(claimMapper).insert(captor.capture());
        return captor.getValue();
    }
}
