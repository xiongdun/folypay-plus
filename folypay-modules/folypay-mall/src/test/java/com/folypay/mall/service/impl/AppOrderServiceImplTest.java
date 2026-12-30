package com.folypay.mall.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.domain.vo.MallStoreVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 对客下单单元测试(金额拆分/归属/库存扣减/各类拒绝情况)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class AppOrderServiceImplTest {

    @Mock
    private MallOrderMapper orderMapper;

    @Mock
    private MallOrderItemMapper orderItemMapper;

    @Mock
    private MallGoodsMapper goodsMapper;

    @Mock
    private MallStoreMapper storeMapper;

    @Mock
    private MallOrderServiceImpl orderService;

    @Mock
    private MallCreditService mallCreditService;

    @Spy
    private MallInstallmentProperties installmentProperties = new MallInstallmentProperties();

    @Mock
    private LambdaCrudChainWrapper<MallOrder, MallOrderVo> orderWrapper;

    @Mock
    private com.folypay.mall.purchase.mapper.MallCollectionOrderMapper collectionOrderMapper;

    @Mock
    private com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper orderDeliveryMapper;

    @InjectMocks
    @Spy
    private AppOrderServiceImpl appOrderService;

    private MallStoreVo store(String status, String supportPickup, String ivaRate) {
        MallStoreVo store = new MallStoreVo();
        store.setStoreId(3L);
        store.setNameEs("Sucursal Centro");
        store.setStatus(status);
        store.setSupportPickup(supportPickup);
        store.setIvaRate(ivaRate == null ? null : new BigDecimal(ivaRate));
        return store;
    }

    private MallGoodsVo goods(long id, String status, String price) {
        MallGoodsVo vo = new MallGoodsVo();
        vo.setGoodsId(id);
        vo.setNameEs("Teléfono");
        vo.setStatus(status);
        vo.setPrice(new BigDecimal(price));
        return vo;
    }

    private AppOrderCreateBo bo(long goodsId, int quantity) {
        AppOrderCreateBo bo = new AppOrderCreateBo();
        bo.setStoreId(3L);
        bo.setContactName("Juan");
        bo.setContactPhone("+525512345678");
        AppOrderCreateBo.Item item = new AppOrderCreateBo.Item();
        item.setGoodsId(goodsId);
        item.setQuantity(quantity);
        bo.setItems(List.of(item));
        return bo;
    }

    private void mockSuccessContext(boolean stockOk) {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        lenient().doReturn("123456").when(appOrderService).generatePickupCode();
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.ENABLE.getCode(), "1", null));
        when(goodsMapper.selectVoById(1L)).thenReturn(goods(1L, GoodsStatusEnum.ON_SHELF.getCode(), "1160.00"));
        when(orderService.deductStock(1L, 2)).thenReturn(stockOk);
    }

    @Test
    void testCreate_SplitsAmountByStoreIvaRateAndBelongsToCustomer() {
        mockSuccessContext(true);

        Long orderId = appOrderService.create(bo(1L, 2));

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).insert(captor.capture());
        MallOrder order = captor.getValue();
        assertEquals(orderId, order.getOrderId());
        assertEquals(7L, order.getUserId());
        assertEquals(3L, order.getStoreId());
        assertEquals("Sucursal Centro", order.getStoreNameEs());
        assertEquals(0, new BigDecimal("2320.00").compareTo(order.getTotalAmount()));
        assertEquals(0, new BigDecimal("16.00").compareTo(order.getIvaRate()));
        assertEquals(0, new BigDecimal("2000.00").compareTo(order.getSubtotalAmount()));
        assertEquals(0, new BigDecimal("320.00").compareTo(order.getIvaAmount()));
        assertEquals("123456", order.getPickupCode());
        assertEquals(PayTypeEnum.CASH_ON_PICKUP.getCode(), order.getPayType());
        assertEquals(OrderStatusEnum.UNPAID.getCode(), order.getStatus());
        assertTrue(order.getOrderNo().startsWith("MO"));
        // 明细保存下单时的三语商品名称与单价
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MallOrderItem>> items = ArgumentCaptor.forClass(List.class);
        verify(orderItemMapper).insertBatch(items.capture());
        MallOrderItem item = items.getValue().get(0);
        assertEquals("Teléfono", item.getGoodsNameEs());
        assertEquals(0, new BigDecimal("1160.00").compareTo(item.getPrice()));
        assertEquals(2, item.getQuantity());
        assertEquals(0, new BigDecimal("2320.00").compareTo(item.getSubtotalAmount()));
        // 下单扣减库存
        verify(orderService).deductStock(1L, 2);
    }

    @Test
    void testCreate_WhenGoodsOffShelf_ThenReject() {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.ENABLE.getCode(), "1", null));
        when(goodsMapper.selectVoById(1L)).thenReturn(goods(1L, GoodsStatusEnum.OFF_SHELF.getCode(), "1160.00"));

        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.create(bo(1L, 2)));
        assertEquals("商品不可购买", ex.getMessage());
        verify(orderMapper, never()).insert(any(MallOrder.class));
        verify(orderService, never()).deductStock(any(), eq(2));
    }

    @Test
    void testCreate_WhenQuantityZero_ThenReject() {
        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.create(bo(1L, 0)));
        assertEquals("购买数量不合法", ex.getMessage());
        verify(orderMapper, never()).insert(any(MallOrder.class));
    }

    @Test
    void testCreate_WhenStockInsufficient_ThenRejectAndNoOrder() {
        mockSuccessContext(false);

        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.create(bo(1L, 2)));
        assertEquals("库存不足", ex.getMessage());
        verify(orderMapper, never()).insert(any(MallOrder.class));
        verify(orderItemMapper, never()).insertBatch(any());
    }

    @Test
    void testCreate_WhenStoreNotPickupable_ThenReject() {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.ENABLE.getCode(), "0", null));

        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.create(bo(1L, 2)));
        assertEquals("该门店不可自提", ex.getMessage());
    }

    @Test
    void testCreate_WhenStoreDisabled_ThenReject() {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.DISABLE.getCode(), "1", null));

        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.create(bo(1L, 2)));
        assertEquals("该门店不可自提", ex.getMessage());
    }

    @Test
    void testCreate_WhenPayTypeUnsupported_ThenReject() {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        AppOrderCreateBo bo = bo(1L, 2);
        bo.setPayType("CREDIT_CARD");

        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.create(bo));
        assertEquals("该支付方式暂不支持", ex.getMessage());
    }

    @Test
    void testCreate_WhenInvoiceIncomplete_ThenReject() {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.ENABLE.getCode(), "1", null));
        AppOrderCreateBo bo = bo(1L, 2);
        bo.setInvoiceRfc("XAXX010101000");
        bo.setInvoiceName("Juan Pérez");
        bo.setInvoicePostalCode("06000");

        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.create(bo));
        assertTrue(ex.getMessage().contains("发票信息不完整"));
    }

    @Test
    void testCreate_WithFullInvoice_Saved() {
        mockSuccessContext(true);
        AppOrderCreateBo bo = bo(1L, 2);
        bo.setInvoiceRfc("XAXX010101000");
        bo.setInvoiceName("Juan Pérez");
        bo.setInvoiceTaxRegime("601");
        bo.setInvoicePostalCode("06000");

        appOrderService.create(bo);

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).insert(captor.capture());
        assertEquals("1", captor.getValue().getInvoiceRequired());
        assertEquals("XAXX010101000", captor.getValue().getInvoiceRfc());
        assertEquals("601", captor.getValue().getInvoiceTaxRegime());
    }

    @Test
    void testCreate_WithoutInvoice_NotRequired() {
        mockSuccessContext(true);

        appOrderService.create(bo(1L, 2));

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).insert(captor.capture());
        assertEquals("0", captor.getValue().getInvoiceRequired());
    }

    @Test
    void testQueryMyById_WhenNotOwner_ThenReject() {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        MallOrderVo other = new MallOrderVo();
        other.setOrderId(1L);
        other.setUserId(8L);
        when(orderService.queryById(1L)).thenReturn(other);

        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.queryMyById(1L));
        assertEquals("订单不存在", ex.getMessage());
    }

    @Test
    void testQueryMyById_WhenOwner_ThenReturned() {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        MallOrderVo mine = new MallOrderVo();
        mine.setOrderId(1L);
        mine.setUserId(7L);
        when(orderService.queryById(1L)).thenReturn(mine);

        assertSame(mine, appOrderService.queryMyById(1L));
    }

    @Test
    void queryMyByIdProjectsFullPayStageFromServerFacts() {
        org.springframework.test.util.ReflectionTestUtils.setField(appOrderService, "collectionOrderMapper",
            collectionOrderMapper);
        org.springframework.test.util.ReflectionTestUtils.setField(appOrderService, "orderDeliveryMapper",
            orderDeliveryMapper);
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        MallOrderVo mine = new MallOrderVo();
        mine.setOrderId(1L);
        mine.setUserId(7L);
        mine.setPayType("FULL");
        mine.setStatus(OrderStatusEnum.UNPAID.getCode());
        when(orderService.queryById(1L)).thenReturn(mine);
        when(orderDeliveryMapper.selectList(any())).thenReturn(List.of());

        when(collectionOrderMapper.selectList(any())).thenReturn(List.of());
        assertEquals("PENDING_PAYMENT", appOrderService.queryMyById(1L).getFullPayStage());

        com.folypay.mall.purchase.domain.MallCollectionOrder pending =
            new com.folypay.mall.purchase.domain.MallCollectionOrder();
        pending.setOrderId(1L);
        pending.setStatus("WAIT_CONFIRM");
        when(collectionOrderMapper.selectList(any())).thenReturn(List.of(pending));
        assertEquals("PAYMENT_CONFIRM", appOrderService.queryMyById(1L).getFullPayStage());

        com.folypay.mall.purchase.domain.MallCollectionOrder paid =
            new com.folypay.mall.purchase.domain.MallCollectionOrder();
        paid.setOrderId(1L);
        paid.setStatus("SUCCESS");
        when(collectionOrderMapper.selectList(any())).thenReturn(List.of(paid));
        assertEquals("DELIVERY", appOrderService.queryMyById(1L).getFullPayStage());

        com.folypay.mall.purchase.domain.MallOrderDelivery confirmed =
            new com.folypay.mall.purchase.domain.MallOrderDelivery();
        confirmed.setOrderId(1L);
        confirmed.setStatus("CONFIRMED");
        when(orderDeliveryMapper.selectList(any())).thenReturn(List.of(confirmed));
        assertEquals("COMPLETED", appOrderService.queryMyById(1L).getFullPayStage());

        mine.setStatus(OrderStatusEnum.CANCELLED.getCode());
        assertNull(appOrderService.queryMyById(1L).getFullPayStage());

        mine.setPayType("INSTALLMENT");
        assertNull(appOrderService.queryMyById(1L).getFullPayStage());
    }

    @Test
    void testCancel_DelegatesToCustomerCancel() {
        when(orderService.cancelByCustomer(1L)).thenReturn(true);

        assertTrue(appOrderService.cancel(1L));
    }

    @Test
    void testGeneratePickupCode_SixDigitsAndUnique() {
        when(orderMapper.lambda()).thenReturn(orderWrapper);
        when(orderWrapper.eq(any(), any())).thenReturn(orderWrapper);
        when(orderWrapper.exists()).thenReturn(false);

        String code = appOrderService.generatePickupCode();

        assertTrue(code.matches("\\d{6}"));
    }

    @Test
    void testCreate_BorderRegionStoreUsesConfiguredIvaRate() {
        lenient().doReturn(7L).when(appOrderService).currentUserId();
        lenient().doReturn("123456").when(appOrderService).generatePickupCode();
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.ENABLE.getCode(), "1", "8.00"));
        when(goodsMapper.selectVoById(1L)).thenReturn(goods(1L, GoodsStatusEnum.ON_SHELF.getCode(), "1080.00"));
        when(orderService.deductStock(1L, 2)).thenReturn(true);

        appOrderService.create(bo(1L, 2));

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).insert(captor.capture());
        assertEquals(0, new BigDecimal("2160.00").compareTo(captor.getValue().getTotalAmount()));
        assertEquals(0, new BigDecimal("2000.00").compareTo(captor.getValue().getSubtotalAmount()));
        assertEquals(0, new BigDecimal("160.00").compareTo(captor.getValue().getIvaAmount()));
    }

    @Test
    void testCreate_InstallmentComputesApplyAmountAndTriggersCredit() {
        installmentProperties.getJourney().setEnabled(true);
        mockSuccessContext(true);
        when(mallCreditService.applyInstallmentCredit(any(), any(), any())).thenReturn("CA1");
        AppOrderCreateBo bo = bo(1L, 2);
        bo.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        bo.setDownPayment(new BigDecimal("320.00"));
        bo.setInstallmentTerm(12);
        bo.setDocumentType("INE");
        bo.setDocumentNumber("INE123");

        appOrderService.create(bo);

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).insert(captor.capture());
        MallOrder order = captor.getValue();
        assertEquals(OrderStatusEnum.PENDING_CREDIT.getCode(), order.getStatus());
        assertEquals(PayTypeEnum.INSTALLMENT.getCode(), order.getPayType());
        assertEquals(0, new BigDecimal("320.00").compareTo(order.getDownPayment()));
        assertEquals(0, new BigDecimal("2000.00").compareTo(order.getInstallmentAmount()));
        assertEquals(12, order.getInstallmentTerm());
        assertEquals("CA1", order.getCreditApplyNo());
        verify(mallCreditService).applyInstallmentCredit(any(), any(), any());
        verify(orderMapper).updateById(any(MallOrder.class));
    }

    @Test
    void testCreate_InstallmentJourneyDisabled_RejectsNewOrderBeforeSideEffects() {
        AppOrderCreateBo bo = bo(1L, 1);
        bo.setPayType(PayTypeEnum.INSTALLMENT.getCode());

        ServiceException error = assertThrows(ServiceException.class, () -> appOrderService.create(bo));

        assertEquals("分期新单暂未开放", error.getMessage());
        verify(orderMapper, never()).insert(any(MallOrder.class));
        verify(mallCreditService, never()).applyInstallmentCredit(any(), any(), any());
    }

    @Test
    void testCreate_InstallmentDownPaymentExceedsTotal_ThenReject() {
        installmentProperties.getJourney().setEnabled(true);
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.ENABLE.getCode(), "1", null));
        when(goodsMapper.selectVoById(1L)).thenReturn(goods(1L, GoodsStatusEnum.ON_SHELF.getCode(), "1160.00"));
        AppOrderCreateBo bo = bo(1L, 2);
        bo.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        bo.setDownPayment(new BigDecimal("2320.00"));
        bo.setInstallmentTerm(12);
        bo.setDocumentType("INE");
        bo.setDocumentNumber("INE123");

        ServiceException ex = assertThrows(ServiceException.class, () -> appOrderService.create(bo));
        assertTrue(ex.getMessage().contains("首付"));
        verify(orderMapper, never()).insert(any(MallOrder.class));
        verify(mallCreditService, never()).applyInstallmentCredit(any(), any(), any());
    }

    @Test
    void testCreateAssistedForStore_FullPaymentPersistsAnonymousAssistedOrderWithoutCredit() {
        lenient().doReturn("123456").when(appOrderService).generatePickupCode();
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.ENABLE.getCode(), "1", null));
        when(goodsMapper.selectVoById(1L)).thenReturn(goods(1L, GoodsStatusEnum.ON_SHELF.getCode(), "1160.00"));
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(orderService.deductStock(1L, 1)).thenReturn(true);
        AppOrderCreateBo bo = assistedBo("OFFLINE");

        Long orderId = appOrderService.createAssistedForStore(bo, 10L, "REQ-ASSISTED-1", false);

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).insert(captor.capture());
        MallOrder order = captor.getValue();
        assertEquals(orderId, order.getOrderId());
        assertNull(order.getUserId());
        assertEquals("", order.getContactName());
        assertEquals("+525512345678", order.getContactPhone());
        assertEquals(64, order.getContactPhoneHash().length());
        assertEquals("52", order.getContactPhoneRegion());
        assertEquals("STORE_ASSISTED", order.getSource());
        assertEquals(PayTypeEnum.FULL.getCode(), order.getPayType());
        assertEquals(OrderStatusEnum.UNPAID.getCode(), order.getStatus());
        assertEquals("OFFLINE", order.getCollectionSource());
        assertEquals(0, BigDecimal.ZERO.compareTo(order.getDownPayment()));
        assertEquals(0, BigDecimal.ZERO.compareTo(order.getInstallmentAmount()));
        assertEquals(0, order.getInstallmentTerm());
        assertNull(order.getVehicleVin());
        assertEquals("UNCLAIMED", order.getClaimStatus());
        assertEquals(10L, order.getEmployeeId());
        assertEquals("REQ-ASSISTED-1", order.getStoreRequestId());
        verify(orderService).deductStock(1L, 1);
        verify(mallCreditService, never()).applyInstallmentCredit(any(), any(), any());
    }

    @Test
    void testCreateAssistedForStore_InstallmentUsesPendingCreditWithoutLegacyCreditSubmission() {
        installmentProperties.getJourney().setEnabled(true);
        lenient().doReturn("123456").when(appOrderService).generatePickupCode();
        when(storeMapper.selectVoById(3L)).thenReturn(store(EnableStatusEnum.ENABLE.getCode(), "1", null));
        when(goodsMapper.selectVoById(1L)).thenReturn(goods(1L, GoodsStatusEnum.ON_SHELF.getCode(), "1160.00"));
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(orderService.deductStock(1L, 1)).thenReturn(true);

        appOrderService.createAssistedForStore(assistedBo("OFFLINE"), 10L, "REQ-ASSISTED-2", true);

        ArgumentCaptor<MallOrder> captor = ArgumentCaptor.forClass(MallOrder.class);
        verify(orderMapper).insert(captor.capture());
        assertEquals(PayTypeEnum.INSTALLMENT.getCode(), captor.getValue().getPayType());
        assertEquals(OrderStatusEnum.PENDING_CREDIT.getCode(), captor.getValue().getStatus());
        assertNull(captor.getValue().getCollectionSource());
        assertEquals(0, captor.getValue().getInstallmentTerm());
        verify(mallCreditService, never()).applyInstallmentCredit(any(), any(), any());
    }

    @Test
    void testCreateAssistedForStore_RejectsSamePhoneInFlightOrderBeforeStock() {
        when(orderMapper.selectCount(any())).thenReturn(1L);

        ServiceException error = assertThrows(ServiceException.class,
            () -> appOrderService.createAssistedForStore(assistedBo("OFFLINE"), 10L, "REQ-ASSISTED-3", false));

        assertEquals("该手机号已有在途代客订单，请先完成或取消后再下单", error.getMessage());
        verify(orderService, never()).deductStock(any(), anyInt());
        verify(orderMapper, never()).insert(any(MallOrder.class));
    }

    @Test
    void testCreateAssistedForStore_InstallmentRejectedWhenJourneyDisabled() {
        installmentProperties.getJourney().setEnabled(false);
        ServiceException error = assertThrows(ServiceException.class,
            () -> appOrderService.createAssistedForStore(assistedBo("OFFLINE"), 10L, "REQ-ASSISTED-4", true));
        assertEquals("分期新单暂未开放", error.getMessage());
        verify(orderMapper, never()).selectCount(any());
        verify(orderMapper, never()).insert(any(MallOrder.class));
    }

    private AppOrderCreateBo assistedBo(String collectionSource) {
        AppOrderCreateBo bo = new AppOrderCreateBo();
        bo.setStoreId(3L);
        bo.setContactPhone("55 1234 5678");
        bo.setContactName("");
        bo.setCollectionSource(collectionSource);
        AppOrderCreateBo.Item item = new AppOrderCreateBo.Item();
        item.setGoodsId(1L);
        item.setQuantity(1);
        bo.setItems(List.of(item));
        return bo;
    }

}
