package com.folypay.mall.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.domain.RemoteInstallmentIntakeBo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallInstallmentSubmission;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import com.folypay.mall.domain.vo.AppInstallmentSubmissionVo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallInstallmentSubmissionMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppInstallmentSubmissionServiceImplTest {

    @Mock
    private AppInstallmentOrderAccess orderAccess;
    @Mock
    private MallInstallmentSubmissionMapper submissionMapper;
    @Mock
    private MallOrderItemMapper orderItemMapper;
    @Mock
    private MallGoodsMapper goodsMapper;
    @Mock
    private MallCreditService mallCreditService;
    @Mock
    private InstallmentProfileValidator profileValidator;

    private AppInstallmentSubmissionServiceImpl submissionService;
    private MallInstallmentProperties installmentProperties;
    private AtomicReference<MallInstallmentSubmission> stored;

    @BeforeEach
    void setUp() {
        installmentProperties = new MallInstallmentProperties();
        installmentProperties.setProductId(22L);
        installmentProperties.getJourney().setEnabled(true);
        submissionService = Mockito.spy(new AppInstallmentSubmissionServiceImpl(orderAccess, submissionMapper,
            orderItemMapper, goodsMapper, mallCreditService, installmentProperties, profileValidator,
            JsonMapper.builder().build()));
        lenient().doReturn(7L).when(submissionService).currentUserId();
        lenient().when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order());
        stored = new AtomicReference<>();
        lenient().when(submissionMapper.selectOne(any())).thenAnswer(invocation -> stored.get());
        lenient().when(submissionMapper.insert(any(MallInstallmentSubmission.class))).thenAnswer(invocation -> {
            stored.set(invocation.getArgument(0));
            return 1;
        });
        lenient().when(submissionMapper.updateById(any(MallInstallmentSubmission.class))).thenReturn(1);
        MallOrderItem item = new MallOrderItem();
        item.setOrderItemId(5L);
        item.setOrderId(1L);
        item.setGoodsId(3L);
        item.setGoodsNameEs("Telefono");
        lenient().when(orderItemMapper.selectList(any())).thenReturn(List.of(item));
        MallGoods goods = new MallGoods();
        goods.setGoodsId(3L);
        goods.setNameEs("Telefono");
        lenient().when(goodsMapper.selectById(3L)).thenReturn(goods);
    }

    @Test
    void firstSubmitUsesOriginalApplyAndServerFactsWithoutNewCreditApplication() {
        when(mallCreditService.submitInstallmentIntake(any())).thenReturn(remoteResult("SUBMITTED", false));

        AppInstallmentSubmissionVo result = submissionService.submit("MO1", bo());

        ArgumentCaptor<RemoteInstallmentIntakeBo> captor = ArgumentCaptor.forClass(RemoteInstallmentIntakeBo.class);
        verify(mallCreditService).submitInstallmentIntake(captor.capture());
        RemoteInstallmentIntakeBo request = captor.getValue();
        assertEquals("REQ1", request.getRequestId());
        assertEquals("MO1", request.getMallOrderNo());
        assertEquals("CA1", request.getCreditApplyNo());
        assertEquals(7L, request.getCustomerId());
        assertEquals("MO1", request.getPayload().getApplyInfo().getMallOrderNo());
        assertEquals(22L, request.getPayload().getApplyInfo().getProductId());
        assertEquals(0, new BigDecimal("8000").compareTo(request.getPayload().getApplyInfo().getApplyAmount()));
        assertEquals(3L, request.getPayload().getApplyInfo().getGoodsId());
        assertEquals("REQ1", request.getPayload().getHeader().getSeqNo());
        assertEquals("MALL_H5", request.getPayload().getHeader().getChannel());
        assertEquals("ACCEPTED", result.getStatus());
        assertFalse(result.getDuplicated());
        assertTrue(stored.get().getPayloadHash().matches("[0-9a-f]{64}"));
        assertTrue(stored.get().getRequestPayload().contains("REQ1"));
        verify(mallCreditService, never()).applyInstallmentCredit(any(), any(), any());
    }

    @Test
    void repeatedSameRequestReturnsOriginalReceiptWithoutSecondRemoteSubmit() {
        when(mallCreditService.submitInstallmentIntake(any())).thenReturn(remoteResult("SUBMITTED", false));
        submissionService.submit("MO1", bo());

        // 使用全新请求对象重试,服务端时间不得导致同报文哈希漂移。
        AppInstallmentSubmissionVo duplicate = submissionService.submit("MO1", bo());

        assertEquals("ACCEPTED", duplicate.getStatus());
        assertTrue(duplicate.getDuplicated());
        assertEquals("CA1", duplicate.getCreditApplyNo());
        verify(mallCreditService, times(1)).submitInstallmentIntake(any());
    }

    @Test
    void sameRequestIdWithDifferentPayloadIsRejected() {
        when(mallCreditService.submitInstallmentIntake(any())).thenReturn(remoteResult("SUBMITTED", false));
        AppInstallmentSubmitBo bo = bo();
        submissionService.submit("MO1", bo);
        bo.getApplication().getCustomerInfo().setMobile("+525500000001");

        ServiceException error = assertThrows(ServiceException.class, () -> submissionService.submit("MO1", bo));

        assertTrue(error.getMessage().startsWith("requestId:"));
        verify(mallCreditService, times(1)).submitInstallmentIntake(any());
    }

    @Test
    void timeoutIsUnknownThenOriginalRequestQueryRecoversAcceptedResult() {
        when(mallCreditService.submitInstallmentIntake(any())).thenThrow(new IllegalStateException("timeout"));
        AppInstallmentSubmitBo bo = bo();
        AppInstallmentSubmissionVo unknown = submissionService.submit("MO1", bo);
        assertEquals("UNKNOWN", unknown.getStatus());
        RemoteApplyResult recovered = remoteResult("DUPLICATE", true);
        when(mallCreditService.getInstallmentIntake("MO1", "CA1", 7L, "REQ1")).thenReturn(recovered);

        AppInstallmentSubmissionVo retry = submissionService.submit("MO1", bo);

        assertEquals("ACCEPTED", retry.getStatus());
        assertTrue(retry.getDuplicated());
        assertNotNull(retry.getAcceptedTime());
        verify(mallCreditService, times(1)).submitInstallmentIntake(any());
        verify(mallCreditService, times(1)).getInstallmentIntake("MO1", "CA1", 7L, "REQ1");
    }

    @Test
    void localFieldErrorDoesNotCreateSubmissionOrCallCredit() {
        doThrow(new ServiceException("customerInfo.mobile: 格式错误"))
            .when(profileValidator).validate(any());

        assertThrows(ServiceException.class, () -> submissionService.submit("MO1", bo()));

        verify(submissionMapper, never()).insert(any(MallInstallmentSubmission.class));
        verify(mallCreditService, never()).submitInstallmentIntake(any());
    }

    @Test
    void conflictingRemoteApplyNoRemainsUnknownNotAccepted() {
        RemoteApplyResult conflict = remoteResult("SUBMITTED", false);
        conflict.setApplyNo("OTHER");
        when(mallCreditService.submitInstallmentIntake(any())).thenReturn(conflict);

        AppInstallmentSubmissionVo result = submissionService.submit("MO1", bo());

        assertEquals("UNKNOWN", result.getStatus());
        assertEquals("CA1", result.getCreditApplyNo());
        assertNull(result.getAcceptedTime());
    }

    @Test
    void disabledJourneyRejectsFirstSubmissionBeforePayloadOrRemoteSideEffects() {
        installmentProperties.getJourney().setEnabled(false);

        ServiceException error = assertThrows(ServiceException.class, () -> submissionService.submit("MO1", bo()));

        assertEquals("分期新旅程暂未开放", error.getMessage());
        verify(submissionMapper, never()).insert(any(MallInstallmentSubmission.class));
        verify(mallCreditService, never()).submitInstallmentIntake(any());
    }

    @Test
    void disabledJourneyStillRecoversExistingUnknownRequest() {
        when(mallCreditService.submitInstallmentIntake(any())).thenThrow(new IllegalStateException("timeout"));
        AppInstallmentSubmitBo bo = bo();
        assertEquals("UNKNOWN", submissionService.submit("MO1", bo).getStatus());
        installmentProperties.getJourney().setEnabled(false);
        when(mallCreditService.getInstallmentIntake("MO1", "CA1", 7L, "REQ1"))
            .thenReturn(remoteResult("DUPLICATE", true));

        AppInstallmentSubmissionVo recovered = submissionService.submit("MO1", bo);

        assertEquals("ACCEPTED", recovered.getStatus());
        verify(mallCreditService).getInstallmentIntake("MO1", "CA1", 7L, "REQ1");
    }

    @Test
    void crossCustomerSubmitIsRejectedBeforeCreditCall() {
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenThrow(new ServiceException("订单不存在"));

        assertThrows(ServiceException.class, () -> submissionService.submit("MO1", bo()));
        verify(submissionMapper, never()).insert(any(MallInstallmentSubmission.class));
        verify(mallCreditService, never()).submitInstallmentIntake(any());
    }

    @Test
    void nonPendingOrderCannotCreateFirstSubmission() {
        MallOrder approved = order();
        approved.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(approved);

        assertThrows(ServiceException.class, () -> submissionService.submit("MO1", bo()));
        verify(submissionMapper, never()).insert(any(MallInstallmentSubmission.class));
        verify(mallCreditService, never()).submitInstallmentIntake(any());
    }

    private AppInstallmentSubmitBo bo() {
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId("REQ1");
        RemoteApplyMessage message = new RemoteApplyMessage();
        message.setHeader(new ApplyHeader());
        ApplyInfo apply = new ApplyInfo();
        // productId/applyAmount由服务端配置与订单补齐,客户无需也不能伪造。
        apply.setMallOrderNo("OTHER");
        message.setApplyInfo(apply);
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setMobile("+525512345678");
        message.setCustomerInfo(customer);
        bo.setApplication(message);
        return bo;
    }

    private MallOrder order() {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setUserId(7L);
        order.setCreditApplyNo("CA1");
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        order.setInstallmentAmount(new BigDecimal("8000"));
        order.setDownPayment(new BigDecimal("2000"));
        order.setTotalAmount(new BigDecimal("10000"));
        order.setInstallmentTerm(12);
        order.setCurrency("MXN");
        return order;
    }

    private RemoteApplyResult remoteResult(String status, boolean duplicated) {
        RemoteApplyResult result = RemoteApplyResult.accepted(11L, "CA1", 7L, duplicated);
        result.setRequestId("REQ1");
        result.setStatus(status);
        return result;
    }
}
