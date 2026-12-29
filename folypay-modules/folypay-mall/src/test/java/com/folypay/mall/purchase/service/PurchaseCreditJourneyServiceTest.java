package com.folypay.mall.purchase.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.AppCreditBehaviorReportBo;
import com.folypay.mall.domain.bo.AppCreditDeviceReportBo;
import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import com.folypay.mall.domain.vo.MallOrderItemVo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.service.impl.InstallmentProfileValidator;
import com.folypay.mall.store.service.StoreEvidenceService;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurchaseCreditJourneyServiceTest {

    @Mock
    private MallPurchaseProperties purchaseProperties;
    @Mock
    private MallOrderMapper orderMapper;
    @Mock
    private MallOrderItemMapper itemMapper;
    @Mock
    private MallGoodsMapper goodsMapper;
    @Mock
    private MallCreditService mallCreditService;
    @Mock
    private IMallOrderService mallOrderService;
    @Mock
    private InstallmentProfileValidator profileValidator;
    @Mock
    private PurchaseOutboxDispatcher outboxDispatcher;
    @Mock
    private StoreEvidenceService storeEvidenceService;
    @Mock
    private LambdaCrudChainWrapper<MallOrder, MallOrderVo> orderQuery;
    @Mock
    private LambdaCrudChainWrapper<MallOrderItem, MallOrderItemVo> itemQuery;

    private PurchaseCreditJourneyService service;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MallOrder.class);
        service = Mockito.spy(new PurchaseCreditJourneyService(purchaseProperties,
            orderMapper, itemMapper, goodsMapper, mallCreditService, mallOrderService, profileValidator,
            outboxDispatcher, storeEvidenceService));
        lenient().doReturn(7L).when(service).currentUserId();
        lenient().when(orderMapper.lambda()).thenReturn(orderQuery);
        lenient().when(orderQuery.eq(any(), any())).thenReturn(orderQuery);
    }

    @Test
    void stateRecoversMissingDraftAndReturnsLatestCreditState() {
        MallOrder pending = order(null);
        MallOrder recovered = order("CA1");
        when(orderQuery.one()).thenReturn(pending);
        when(outboxDispatcher.recoverCreditDraft(101L)).thenReturn(true);
        when(orderMapper.selectById(101L)).thenReturn(recovered);
        RemoteCreditGrantStateVo creditState = new RemoteCreditGrantStateVo();
        creditState.setApplyNo("CA1");
        creditState.setLatestVersion(1);
        when(mallCreditService.getCreditGrantState("MP1", 7L)).thenReturn(null, creditState);

        RemoteCreditGrantStateVo result = service.state("MP1");

        assertSame(creditState, result);
        verify(outboxDispatcher).recoverCreditDraft(101L);
        verify(mallCreditService, Mockito.times(2)).getCreditGrantState("MP1", 7L);
    }

    @Test
    void stateReturnsWaitingNullWhenDraftRecoveryStillNotReady() {
        when(orderQuery.one()).thenReturn(order(null));
        when(outboxDispatcher.recoverCreditDraft(101L)).thenReturn(false);
        when(orderMapper.selectById(101L)).thenReturn(order(null));

        assertNull(service.state("MP1"));

        verify(outboxDispatcher).recoverCreditDraft(101L);
        verify(mallCreditService, Mockito.times(2)).getCreditGrantState("MP1", 7L);
    }

    @Test
    void stateHealsMissingOrderApplyNoWhenCreditDraftAlreadyExists() {
        when(orderQuery.one()).thenReturn(order(null));
        RemoteCreditGrantStateVo creditState = new RemoteCreditGrantStateVo();
        creditState.setApplyNo("CA1");
        creditState.setLatestVersion(1);
        creditState.setNextStep("IDENTITY");
        when(mallCreditService.getCreditGrantState("MP1", 7L)).thenReturn(creditState);
        when(orderMapper.update(org.mockito.ArgumentMatchers.isNull(), Mockito.any())).thenReturn(1);

        RemoteCreditGrantStateVo result = service.state("MP1");

        assertSame(creditState, result);
        verify(outboxDispatcher, never()).recoverCreditDraft(any());
        verify(orderMapper).update(org.mockito.ArgumentMatchers.isNull(), Mockito.any());
    }

    @Test
    void saveDraftAcceptsPartialProfileWithoutFullValidation() {
        MallOrder order = order("CA1");
        order.setTotalAmount(new java.math.BigDecimal("10000"));
        order.setDownPayment(new java.math.BigDecimal("2000"));
        order.setInstallmentAmount(new java.math.BigDecimal("8000"));
        order.setInstallmentTerm(12);
        order.setCurrency("MXN");
        when(orderQuery.one()).thenReturn(order);
        when(itemMapper.lambda()).thenReturn(itemQuery);
        when(itemQuery.eq(any(), any())).thenReturn(itemQuery);
        when(itemQuery.orderByAsc(any(SFunction.class))).thenReturn(itemQuery);
        when(itemQuery.last(org.mockito.ArgumentMatchers.anyString())).thenReturn(itemQuery);
        when(itemQuery.one()).thenReturn(null);
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId("DRAFT-1");
        RemoteApplyMessage message = new RemoteApplyMessage();
        message.setHeader(new ApplyHeader());
        message.setApplyInfo(new ApplyInfo());
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setCustomerName("Partial");
        message.setCustomerInfo(customer);
        bo.setApplication(message);

        service.saveDraft("MP1", bo);

        verify(profileValidator, never()).validate(any());
        verify(mallCreditService, never()).getCreditGrantState("MP1", 7L);
        org.mockito.ArgumentCaptor<RemoteCreditDraftSaveBo> captor =
            org.mockito.ArgumentCaptor.forClass(RemoteCreditDraftSaveBo.class);
        verify(mallCreditService).saveCreditDraft(captor.capture());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(0, new java.math.BigDecimal("8000").compareTo(
            captor.getValue().getApplication().getApplyInfo().getApplyAmount()));
        assertEquals("Partial", captor.getValue().getApplication().getCustomerInfo().getCustomerName());
    }

    @Test
    void saveDraftBackfillsBlankOrderApplyNoFromCreditState() {
        MallOrder order = order("");
        order.setTotalAmount(new java.math.BigDecimal("10000"));
        order.setDownPayment(new java.math.BigDecimal("2000"));
        order.setInstallmentAmount(new java.math.BigDecimal("8000"));
        order.setInstallmentTerm(12);
        order.setCurrency("MXN");
        when(orderQuery.one()).thenReturn(order);
        when(itemMapper.lambda()).thenReturn(itemQuery);
        when(itemQuery.eq(any(), any())).thenReturn(itemQuery);
        when(itemQuery.orderByAsc(any(SFunction.class))).thenReturn(itemQuery);
        when(itemQuery.last(org.mockito.ArgumentMatchers.anyString())).thenReturn(itemQuery);
        when(itemQuery.one()).thenReturn(null);
        RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
        state.setApplyNo("CA1");
        state.setLatestVersion(1);
        when(mallCreditService.getCreditGrantState("MP1", 7L)).thenReturn(state);
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId("DRAFT-2");
        RemoteApplyMessage message = new RemoteApplyMessage();
        message.setHeader(new ApplyHeader());
        message.setApplyInfo(new ApplyInfo());
        message.setCustomerInfo(new CustomerBasicInfo());
        bo.setApplication(message);

        service.saveDraft("MP1", bo);

        org.mockito.ArgumentCaptor<RemoteCreditDraftSaveBo> captor =
            org.mockito.ArgumentCaptor.forClass(RemoteCreditDraftSaveBo.class);
        verify(mallCreditService).saveCreditDraft(captor.capture());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals("CA1", order.getCreditApplyNo());
        verify(orderMapper).update(org.mockito.ArgumentMatchers.isNull(), Mockito.any());
    }

    @Test
    void getDraftReturnsLatestEditableCreditDraftForOwnedOrder() {
        when(orderQuery.one()).thenReturn(order("CA1"));
        RemoteCreditDraftVo draft = new RemoteCreditDraftVo();
        draft.setApplyNo("CA1");
        draft.setVersion(3);
        when(mallCreditService.getLatestCreditDraft("MP1", 7L, "CA1")).thenReturn(draft);

        assertSame(draft, service.getDraft("MP1"));

        verify(mallCreditService).getLatestCreditDraft("MP1", 7L, "CA1");
    }

    @Test
    void submitRejectsIdentityPendingBeforeSavingOrFreezingCreditDraft() {
        MallOrder order = order("CA1");
        order.setTotalAmount(new java.math.BigDecimal("10000"));
        order.setDownPayment(new java.math.BigDecimal("2000"));
        order.setInstallmentAmount(new java.math.BigDecimal("8000"));
        order.setInstallmentTerm(12);
        order.setCurrency("MXN");
        when(orderQuery.one()).thenReturn(order);
        when(itemMapper.lambda()).thenReturn(itemQuery);
        when(itemQuery.eq(any(), any())).thenReturn(itemQuery);
        when(itemQuery.orderByAsc(any(SFunction.class))).thenReturn(itemQuery);
        when(itemQuery.last(org.mockito.ArgumentMatchers.anyString())).thenReturn(itemQuery);
        when(itemQuery.one()).thenReturn(null);
        RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
        state.setApplyNo("CA1");
        state.setLatestVersion(2);
        state.setLatestVersionStatus("DRAFT");
        state.setNextStep("IDENTITY");
        when(mallCreditService.getCreditGrantState("MP1", 7L)).thenReturn(state);
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId("SUBMIT-1");
        RemoteApplyMessage message = new RemoteApplyMessage();
        message.setHeader(new ApplyHeader());
        message.setApplyInfo(new ApplyInfo());
        message.setCustomerInfo(new CustomerBasicInfo());
        bo.setApplication(message);

        ServiceException error = assertThrows(ServiceException.class, () -> service.submit("MP1", bo));

        assertEquals("请先完成身份验证，再正式提交授信申请", error.getMessage());
        verify(mallCreditService, never()).saveCreditDraft(any());
        verify(mallCreditService, never()).submitCreditVersion(any());
    }

    @Test
    void submitReturnsRecoveredVersionWhenRetryingOriginalRequestId() {
        when(orderQuery.one()).thenReturn(order("CA1"));
        RemoteCreditVersionVo recovered = new RemoteCreditVersionVo();
        recovered.setRequestId("SUBMIT-1");
        recovered.setVersion(2);
        recovered.setStatus("FROZEN");
        when(mallCreditService.getCreditVersionByRequest("SUBMIT-1", 7L, "MP1")).thenReturn(recovered);
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId("SUBMIT-1");
        bo.setApplication(new RemoteApplyMessage());

        RemoteCreditVersionVo result = service.submit("MP1", bo);

        assertSame(recovered, result);
        verify(mallCreditService, never()).getCreditGrantState(any(), any());
        verify(mallCreditService, never()).saveCreditDraft(any());
        verify(mallCreditService, never()).submitCreditVersion(any());
    }

    @Test
    void stateRejectsOtherCustomersBeforeDraftRecovery() {
        MallOrder other = order(null);
        other.setUserId(8L);
        when(orderQuery.one()).thenReturn(other);

        assertThrows(ServiceException.class, () -> service.state("MP1"));

        verify(outboxDispatcher, never()).recoverCreditDraft(any());
        verify(mallCreditService, never()).getCreditGrantState(any(), any());
    }

    @Test
    void reportDeviceForwardsOwnedOrderContextAndDevice() {
        when(orderQuery.one()).thenReturn(order("CA1"));
        AppCreditDeviceReportBo bo = new AppCreditDeviceReportBo();
        DeviceInfo device = new DeviceInfo();
        device.setDeviceId("H5-DEVICE");
        device.setCaptureSource("H5");
        bo.setDevice(device);
        RemoteCreditDeviceReportResult result = new RemoteCreditDeviceReportResult();
        result.setAccepted(true);
        when(mallCreditService.reportCreditDevice(any())).thenReturn(result);

        assertSame(result, service.reportDevice("MP1", bo));

        org.mockito.ArgumentCaptor<RemoteCreditDeviceReportBo> captor =
            org.mockito.ArgumentCaptor.forClass(RemoteCreditDeviceReportBo.class);
        verify(mallCreditService).reportCreditDevice(captor.capture());
        assertEquals("MP1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerUserId());
        assertEquals("H5-DEVICE", captor.getValue().getDevice().getDeviceId());
    }

    @Test
    void reportBehaviorRejectsCrossCustomerOrderBeforeCallingCredit() {
        MallOrder other = order("CA1");
        other.setUserId(99L);
        when(orderQuery.one()).thenReturn(other);
        AppCreditBehaviorReportBo bo = new AppCreditBehaviorReportBo();
        bo.setBatchNo("BATCH-1");
        var event = new com.folypay.credit.api.domain.RemoteCreditBehaviorEventItemBo();
        event.setEventNo("EVT-1");
        event.setEventType("PAGE_ENTER");
        event.setEventTime(java.time.LocalDateTime.now());
        bo.setEvents(java.util.List.of(event));

        assertThrows(ServiceException.class, () -> service.reportBehaviorEvents("MP1", bo));

        verify(mallCreditService, never()).reportCreditBehaviorEvents(any());
    }

    @Test
    void reportBehaviorForwardsOwnedOrderAndBatchWithoutClientIdentity() {
        when(orderQuery.one()).thenReturn(order("CA1"));
        AppCreditBehaviorReportBo bo = new AppCreditBehaviorReportBo();
        bo.setBatchNo("BATCH-1");
        bo.setSessionId("SESSION-1");
        bo.setSourcePlatform("H5");
        bo.setDeviceId("RAW-DEVICE");
        var event = new com.folypay.credit.api.domain.RemoteCreditBehaviorEventItemBo();
        event.setEventNo("EVT-1");
        event.setEventType("PAGE_ENTER");
        event.setEventTime(java.time.LocalDateTime.now());
        bo.setEvents(java.util.List.of(event));
        RemoteCreditBehaviorReceiptVo result = new RemoteCreditBehaviorReceiptVo();
        result.setAccepted(true);
        when(mallCreditService.reportCreditBehaviorEvents(any())).thenReturn(result);

        assertSame(result, service.reportBehaviorEvents("MP1", bo));

        org.mockito.ArgumentCaptor<RemoteCreditBehaviorReportBo> captor =
            org.mockito.ArgumentCaptor.forClass(RemoteCreditBehaviorReportBo.class);
        verify(mallCreditService).reportCreditBehaviorEvents(captor.capture());
        assertEquals("MP1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerUserId());
        assertEquals("BATCH-1", captor.getValue().getBatchNo());
        assertEquals(1, captor.getValue().getEvents().size());
    }

    @Test
    void renewOfferForwardsOwnedOrderAndCustomerActor() {
        when(orderQuery.one()).thenReturn(order("CA1"));
        var result = new com.folypay.credit.api.domain.RemoteCreditActionVo();
        result.setStatus("SUCCESS");
        result.setActionType("OFFER_RENEW");
        when(mallCreditService.renewCreditOffer(any())).thenReturn(result);
        var bo = new com.folypay.mall.purchase.domain.bo.PurchaseCreditRenewBo();
        bo.setRequestId("RENEW-1");
        bo.setOfferId(21L);
        bo.setOfferVersion(3);

        assertSame(result, service.renewOffer("MP1", bo));

        org.mockito.ArgumentCaptor<com.folypay.credit.api.domain.RemoteCreditOfferRenewBo> captor =
            org.mockito.ArgumentCaptor.forClass(com.folypay.credit.api.domain.RemoteCreditOfferRenewBo.class);
        verify(mallCreditService).renewCreditOffer(captor.capture());
        assertEquals("RENEW-1", captor.getValue().getRequestId());
        assertEquals("CUSTOMER", captor.getValue().getActorType());
        assertEquals(7L, captor.getValue().getCustomerUserId());
        assertEquals("MP1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(21L, captor.getValue().getOfferId());
        assertEquals(3, captor.getValue().getOfferVersion());
    }

    @Test
    void assistedOrderWithoutDraftReturnsFillDraftAndRejectsUnclaimedOrOtherCustomer() {
        stubEmptyItemQuery();
        MallOrder assisted = assistedOrder();
        when(orderQuery.one()).thenReturn(assisted);
        when(mallCreditService.getCreditGrantState("MP1", 7L)).thenReturn(null);

        RemoteCreditGrantStateVo state = service.state("MP1");

        assertEquals("FILL_DRAFT", state.getNextStep());
        assertEquals(Boolean.FALSE, state.getProfileSaved());
        assertEquals(0, new java.math.BigDecimal("10000").compareTo(state.getGoodsPrice()));
        assertEquals(Boolean.TRUE, state.getPlanSelectionRequired());
        assertEquals(Boolean.FALSE, state.getCanConfirm());
        assertEquals(Boolean.FALSE, state.getCanSelectPlan());
        verify(outboxDispatcher, never()).recoverCreditDraft(any());

        assisted.setUserId(8L);
        assertThrows(ServiceException.class, () -> service.state("MP1"));
        assisted.setUserId(null);
        ServiceException unclaimed = assertThrows(ServiceException.class, () -> service.state("MP1"));
        assertEquals("订单不存在或无权访问", unclaimed.getMessage());
    }

    @Test
    void assistedStateAfterPlanSelectionIsNotRequiredToSelectAgain() {
        stubEmptyItemQuery();
        MallOrder assisted = assistedOrder();
        assisted.setCreditApplyNo("CA1");
        assisted.setDownPayment(new java.math.BigDecimal("2000"));
        assisted.setInstallmentAmount(new java.math.BigDecimal("8000"));
        assisted.setInstallmentTerm(12);
        when(orderQuery.one()).thenReturn(assisted);
        RemoteCreditGrantStateVo creditState = new RemoteCreditGrantStateVo();
        creditState.setApplyNo("CA1");
        creditState.setLatestVersion(2);
        creditState.setCanConfirm(Boolean.TRUE);
        when(mallCreditService.getCreditGrantState("MP1", 7L)).thenReturn(creditState);

        RemoteCreditGrantStateVo result = service.state("MP1");

        assertSame(creditState, result);
        assertEquals(Boolean.FALSE, result.getPlanSelectionRequired());
        assertEquals(Boolean.TRUE, result.getCanConfirm());
        verify(outboxDispatcher, never()).recoverCreditDraft(any());
    }

    @Test
    void assistedFirstDraftSaveUsesOrderStableRequestAndTemporaryPlan() {
        MallOrder assisted = assistedOrder();
        when(orderQuery.one()).thenReturn(assisted);
        MallOrderItem item = new MallOrderItem();
        item.setOrderId(101L);
        item.setGoodsId(201L);
        item.setGoodsNameEs("Moto");
        when(itemMapper.lambda()).thenReturn(itemQuery);
        when(itemQuery.eq(any(), any())).thenReturn(itemQuery);
        when(itemQuery.orderByAsc(any(SFunction.class))).thenReturn(itemQuery);
        when(itemQuery.last(org.mockito.ArgumentMatchers.anyString())).thenReturn(itemQuery);
        when(itemQuery.one()).thenReturn(item);
        MallGoods goods = new MallGoods();
        goods.setGoodsId(201L);
        goods.setNameEs("Moto");
        goods.setMinDownPayment(new java.math.BigDecimal("2000"));
        when(goodsMapper.selectById(201L)).thenReturn(goods);
        RemoteCreditVersionVo created = new RemoteCreditVersionVo();
        created.setApplyNo("CA1");
        created.setVersion(1);
        when(mallCreditService.createCreditDraft(any())).thenReturn(created);
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId("DRAFT-1");
        RemoteApplyMessage message = new RemoteApplyMessage();
        message.setHeader(new ApplyHeader());
        message.setApplyInfo(new ApplyInfo());
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setCustomerName("Sofía");
        message.setCustomerInfo(customer);
        bo.setApplication(message);

        RemoteCreditVersionVo result = service.saveDraft("MP1", bo);

        assertSame(created, result);
        org.mockito.ArgumentCaptor<com.folypay.credit.api.domain.RemoteCreditDraftCreateBo> captor =
            org.mockito.ArgumentCaptor.forClass(com.folypay.credit.api.domain.RemoteCreditDraftCreateBo.class);
        verify(mallCreditService).createCreditDraft(captor.capture());
        assertEquals("MP1", captor.getValue().getRequestId());
        assertEquals(7L, captor.getValue().getCustomerUserId());
        assertEquals(0, new java.math.BigDecimal("10000").compareTo(
            captor.getValue().getApplication().getApplyInfo().getGoodsPrice()));
        assertEquals(0, new java.math.BigDecimal("2000").compareTo(
            captor.getValue().getApplication().getApplyInfo().getDownPayment()));
        assertEquals(0, new java.math.BigDecimal("8000").compareTo(
            captor.getValue().getApplication().getApplyInfo().getApplyAmount()));
        assertEquals(12, captor.getValue().getApplication().getApplyInfo().getApplyTerm());
        assertEquals("CA1", assisted.getCreditApplyNo());
        assertEquals("Sofía", assisted.getContactName());
        verify(profileValidator).validate(message);
        verify(mallCreditService, never()).saveCreditDraft(any());
    }

    @Test
    void assistedFirstDraftSaveRecoversOriginalRequestAfterTimeoutWithoutSecondCreate() {
        MallOrder assisted = assistedOrder();
        when(orderQuery.one()).thenReturn(assisted);
        when(itemMapper.lambda()).thenReturn(itemQuery);
        when(itemQuery.eq(any(), any())).thenReturn(itemQuery);
        when(itemQuery.orderByAsc(any(SFunction.class))).thenReturn(itemQuery);
        when(itemQuery.last(org.mockito.ArgumentMatchers.anyString())).thenReturn(itemQuery);
        when(itemQuery.one()).thenReturn(null);
        when(mallCreditService.createCreditDraft(any())).thenThrow(new ServiceException("timeout"));
        RemoteCreditGrantStateVo recovered = new RemoteCreditGrantStateVo();
        recovered.setApplyNo("CA1");
        recovered.setLatestVersion(1);
        when(mallCreditService.getCreditGrantState("MP1", 7L)).thenReturn(recovered);
        RemoteCreditVersionVo original = new RemoteCreditVersionVo();
        original.setApplyNo("CA1");
        original.setVersion(1);
        when(mallCreditService.getCreditVersionByRequest("MP1", 7L, "MP1")).thenReturn(original);
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId("DRAFT-1");
        RemoteApplyMessage message = new RemoteApplyMessage();
        message.setHeader(new ApplyHeader());
        message.setApplyInfo(new ApplyInfo());
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setCustomerName("Sofía");
        message.setCustomerInfo(customer);
        bo.setApplication(message);

        RemoteCreditVersionVo result = service.saveDraft("MP1", bo);

        assertSame(original, result);
        assertEquals("CA1", assisted.getCreditApplyNo());
        assertEquals("Sofía", assisted.getContactName());
        verify(mallCreditService).createCreditDraft(any());
        verify(mallCreditService, never()).saveCreditDraft(any());
    }

    @Test
    void assistedStateIncludesOrderStatusForDeliveryAndRepaymentNavigation() {
        stubEmptyItemQuery();
        MallOrder assisted = assistedOrder();
        assisted.setCreditApplyNo("CA1");
        assisted.setStatus(OrderStatusEnum.DISBURSING.getCode());
        when(orderQuery.one()).thenReturn(assisted);
        RemoteCreditGrantStateVo creditState = new RemoteCreditGrantStateVo();
        creditState.setApplyNo("CA1");
        creditState.setLatestVersion(2);
        when(mallCreditService.getCreditGrantState("MP1", 7L)).thenReturn(creditState);

        RemoteCreditGrantStateVo result = service.state("MP1");

        assertEquals(OrderStatusEnum.DISBURSING.getCode(), result.getOrderStatus());
        verify(outboxDispatcher, never()).recoverCreditDraft(any());
    }

    @Test
    void assistedSelectOfferRejectsZeroDownBeforeDelegatingToCredit() {
        var bo = new com.folypay.mall.purchase.domain.bo.PurchaseCreditSelectBo();
        bo.setRequestId("SEL-ZERO");
        bo.setDownPayment(java.math.BigDecimal.ZERO);
        bo.setTerm(12);

        ServiceException error = assertThrows(ServiceException.class, () -> service.selectOffer("MP1", bo));

        assertEquals("首付金额必须大于0", error.getMessage());
        verify(mallCreditService, never()).selectCreditOffer(any());
    }

    @Test
    void assistedSelectOfferDelegatesToCreditAndWritesBackOrderPlan() {
        MallOrder assisted = assistedOrder();
        assisted.setCreditApplyNo("CA1");
        when(orderQuery.one()).thenReturn(assisted);
        var receipt = new com.folypay.credit.api.domain.RemoteCreditActionVo();
        receipt.setStatus("SUCCESS");
        receipt.setAdjustedAmount(new java.math.BigDecimal("8000"));
        when(mallCreditService.selectCreditOffer(any())).thenReturn(receipt);
        var bo = new com.folypay.mall.purchase.domain.bo.PurchaseCreditSelectBo();
        bo.setRequestId("SEL-1");
        bo.setDownPayment(new java.math.BigDecimal("2000"));
        bo.setTerm(12);

        assertSame(receipt, service.selectOffer("MP1", bo));

        org.mockito.ArgumentCaptor<com.folypay.credit.api.domain.RemoteCreditOfferSelectBo> captor =
            org.mockito.ArgumentCaptor.forClass(com.folypay.credit.api.domain.RemoteCreditOfferSelectBo.class);
        verify(mallCreditService).selectCreditOffer(captor.capture());
        assertEquals("SEL-1", captor.getValue().getRequestId());
        assertEquals("CUSTOMER", captor.getValue().getActorType());
        assertEquals(7L, captor.getValue().getCustomerUserId());
        assertEquals("MP1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(0, new java.math.BigDecimal("2000").compareTo(captor.getValue().getDownPayment()));
        assertEquals(12, captor.getValue().getTerm());
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<MallOrder>>
            update = org.mockito.ArgumentCaptor.forClass(
                com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(orderMapper).update(org.mockito.ArgumentMatchers.isNull(), update.capture());
        assertEquals(true, update.getValue().getParamNameValuePairs().values().stream()
            .map(String::valueOf).anyMatch(value -> value.equals("8000")));
        assertEquals(true, update.getValue().getParamNameValuePairs().values().stream()
            .map(String::valueOf).anyMatch(value -> value.equals("2000")));
        assertEquals(true, update.getValue().getParamNameValuePairs().values().contains(12));
    }

    @Test
    void assistedConfirmIsBlockedUntilPlanSelectedThenForwardsVersionedRequest() {
        MallOrder assisted = assistedOrder();
        assisted.setCreditApplyNo("CA1");
        when(orderQuery.one()).thenReturn(assisted);
        var bo = new com.folypay.mall.purchase.domain.bo.PurchaseCreditConfirmBo();
        bo.setRequestId("CONF-1");
        bo.setOfferId(21L);
        bo.setOfferVersion(2);

        ServiceException blocked = assertThrows(ServiceException.class, () -> service.confirmOffer("MP1", bo));
        assertEquals("请先选择首付与期数方案，再确认授信方案", blocked.getMessage());
        verify(mallCreditService, never()).confirmCreditOffer(any());

        assisted.setDownPayment(new java.math.BigDecimal("2000"));
        assisted.setInstallmentAmount(new java.math.BigDecimal("8000"));
        assisted.setInstallmentTerm(12);
        var receipt = new com.folypay.credit.api.domain.RemoteCreditActionVo();
        receipt.setStatus("SUCCESS");
        when(mallCreditService.confirmCreditOffer(any())).thenReturn(receipt);

        assertSame(receipt, service.confirmOffer("MP1", bo));
        org.mockito.ArgumentCaptor<com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo> captor =
            org.mockito.ArgumentCaptor.forClass(com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo.class);
        verify(mallCreditService).confirmCreditOffer(captor.capture());
        assertEquals("CONF-1", captor.getValue().getRequestId());
        assertEquals("CUSTOMER", captor.getValue().getActorType());
        assertEquals(7L, captor.getValue().getCustomerUserId());
        assertEquals("MP1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(21L, captor.getValue().getOfferId());
        assertEquals(2, captor.getValue().getOfferVersion());
    }

    @Test
    void flowLessOrderWithoutStoreAssistedSourceIsStillDenied() {
        MallOrder dangling = assistedOrder();
        dangling.setSource("STORE_PC");
        when(orderQuery.one()).thenReturn(dangling);
        assertThrows(ServiceException.class, () -> service.state("MP1"));
    }

    private MallOrder assistedOrder() {
        MallOrder order = new MallOrder();
        order.setOrderId(101L);
        order.setOrderNo("MP1");
        order.setUserId(7L);
        order.setPurchaseProcessId(null);
        order.setSource("STORE_ASSISTED");
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setTotalAmount(new java.math.BigDecimal("10000"));
        order.setCurrency("MXN");
        order.setDownPayment(java.math.BigDecimal.ZERO);
        order.setInstallmentAmount(java.math.BigDecimal.ZERO);
        order.setInstallmentTerm(0);
        order.setContactName("");
        return order;
    }

    private void stubEmptyItemQuery() {
        when(itemMapper.lambda()).thenReturn(itemQuery);
        when(itemQuery.eq(any(), any())).thenReturn(itemQuery);
        when(itemQuery.orderByAsc(any(SFunction.class))).thenReturn(itemQuery);
        when(itemQuery.last(org.mockito.ArgumentMatchers.anyString())).thenReturn(itemQuery);
        when(itemQuery.one()).thenReturn(null);
    }

    @Test
    void vehicleEvidenceRequiresOwnedOrderAndDelegatesToStoreEvidenceService() {
        when(orderQuery.one()).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.vehicleEvidence("MP1"));
        assertThrows(ServiceException.class, () -> service.saveVehicleEvidence("MP1",
            new StoreWorkbenchModels.VehicleEvidenceRequest()));
        verify(storeEvidenceService, never()).getCustomerVehicleEvidence(any());

        MallOrder owned = order("CA1");
        when(orderQuery.one()).thenReturn(owned);
        StoreWorkbenchModels.VehicleEvidenceResponse response =
            new StoreWorkbenchModels.VehicleEvidenceResponse();
        response.setVersion(2);
        when(storeEvidenceService.getCustomerVehicleEvidence(owned)).thenReturn(response);
        assertSame(response, service.vehicleEvidence("MP1"));

        StoreWorkbenchModels.VehicleEvidenceRequest request = new StoreWorkbenchModels.VehicleEvidenceRequest();
        request.setExpectedVersion(1);
        request.setImages(java.util.Map.of("STAMP",
            "oss://store/evidence/MP1/STAMP/0123456789abcdef0123456789abcdef.enc"));
        when(storeEvidenceService.saveCustomerVehicleEvidence(owned, request)).thenReturn(response);
        assertSame(response, service.saveVehicleEvidence("MP1", request));
    }

    @Test
    void vehicleEvidenceAllowsOwnedActiveFullOrderAndRejectsCancelledOrOtherCustomer() {
        MallOrder full = new MallOrder();
        full.setOrderId(102L);
        full.setOrderNo("MF1");
        full.setUserId(7L);
        full.setSource("STORE_ASSISTED");
        full.setPayType(PayTypeEnum.FULL.getCode());
        full.setStatus(OrderStatusEnum.UNPAID.getCode());
        StoreWorkbenchModels.VehicleEvidenceResponse response =
            new StoreWorkbenchModels.VehicleEvidenceResponse();
        response.setVersion(1);
        StoreWorkbenchModels.VehicleEvidenceRequest request = new StoreWorkbenchModels.VehicleEvidenceRequest();
        request.setExpectedVersion(1);
        request.setImages(java.util.Map.of("STAMP",
            "oss://store/evidence/MF1/STAMP/0123456789abcdef0123456789abcdef.enc"));
        when(orderQuery.one()).thenReturn(full);
        when(storeEvidenceService.getCustomerVehicleEvidence(full)).thenReturn(response);
        when(storeEvidenceService.saveCustomerVehicleEvidence(full, request)).thenReturn(response);

        assertSame(response, service.vehicleEvidence("MF1"));
        assertSame(response, service.saveVehicleEvidence("MF1", request));

        full.setStatus(OrderStatusEnum.CANCELLED.getCode());
        assertThrows(ServiceException.class, () -> service.vehicleEvidence("MF1"));

        full.setStatus(OrderStatusEnum.UNPAID.getCode());
        full.setUserId(8L);
        assertThrows(ServiceException.class, () -> service.saveVehicleEvidence("MF1", request));
    }

    private MallOrder order(String creditApplyNo) {
        MallOrder order = new MallOrder();
        order.setOrderId(101L);
        order.setOrderNo("MP1");
        order.setUserId(7L);
        order.setPurchaseProcessId(201L);
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setCreditApplyNo(creditApplyNo);
        return order;
    }
}
