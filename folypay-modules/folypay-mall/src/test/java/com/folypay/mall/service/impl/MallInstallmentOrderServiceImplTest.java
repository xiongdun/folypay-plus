package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 商城分期交付、取消和主动对账状态机测试。 */
@ExtendWith(MockitoExtension.class)
class MallInstallmentOrderServiceImplTest {

    @Mock private MallOrderMapper orderMapper;
    @Mock private MallOrderItemMapper orderItemMapper;
    @Mock private MallGoodsMapper goodsMapper;
    @Mock private MallCreditService mallCreditService;
    @Mock private LambdaCrudChainWrapper<MallOrder, MallOrderVo> orderQuery;
    @Mock private LambdaCrudChainWrapper<MallGoods, MallGoodsVo> goodsWrapper;

    private MallOrderServiceImpl service;

    @BeforeEach
    void setup() {
        initTable(MallOrder.class);
        initTable(MallOrderItem.class);
        service = new MallOrderServiceImpl(orderMapper, orderItemMapper, goodsMapper, mallCreditService);
        lenient().when(orderMapper.lambda()).thenReturn(orderQuery);
        lenient().when(orderQuery.eq(any(), any())).thenReturn(orderQuery);
        lenient().when(orderMapper.update(isNull(), any())).thenReturn(1);
    }

    private static void initTable(Class<?> type) {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), type);
    }

    private MallOrder order(String status) {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setUserId(9L);
        order.setStatus(status);
        order.setCreditContractNo("CC1");
        order.setPayType("INSTALLMENT");
        order.setInstallmentAmount(new BigDecimal("8000"));
        order.setInstallmentTerm(12);
        if (OrderStatusEnum.DISBURSING.getCode().equals(status)
            || OrderStatusEnum.REPAYING.getCode().equals(status)) {
            order.setLoanRequestId("LRMO1");
        }
        return order;
    }

    private RemoteLoanApplyVo result(String status) {
        RemoteLoanApplyVo result = new RemoteLoanApplyVo();
        result.setStatus(status);
        result.setLoanRequestId("LRMO1");
        result.setMessage(status);
        return result;
    }

    private com.baomidou.mybatisplus.core.conditions.AbstractWrapper<MallOrder, ?, ?> capturedUpdate() {
        ArgumentCaptor<Wrapper<MallOrder>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(orderMapper, atLeastOnce()).update(isNull(), captor.capture());
        return (com.baomidou.mybatisplus.core.conditions.AbstractWrapper<MallOrder, ?, ?>) captor.getValue();
    }

    @Test
    void deliverPersistsStableRequestAndAcceptedResultStaysDisbursing() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(orderQuery.one()).thenReturn(order);
        when(mallCreditService.applyInstallmentLoan(order)).thenReturn(result("ACCEPTED"));

        assertTrue(service.deliver(1L));

        assertEquals(OrderStatusEnum.DISBURSING.getCode(), order.getStatus());
        assertEquals("LRMO1", order.getLoanRequestId());
        assertNotNull(order.getDeliverTime());
        assertNull(order.getBillNo());
        assertTrue(capturedUpdate().getParamNameValuePairs().containsValue("DISBURSING"));
        verify(mallCreditService).applyInstallmentLoan(order);
    }

    @Test
    void deliverRemoteTimeoutKeepsRecoverableDisbursingFact() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(mallCreditService.applyInstallmentLoan(order)).thenThrow(new RuntimeException("timeout"));

        assertTrue(service.deliver(1L));

        assertEquals(OrderStatusEnum.DISBURSING.getCode(), order.getStatus());
        assertEquals("LRMO1", order.getLoanRequestId());
        assertNotNull(order.getDeliverTime());
        verify(orderMapper, times(1)).update(isNull(), any());
    }

    @Test
    void finalSuccessIsTheOnlyResultThatMovesToRepayingWithBill() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        when(orderQuery.one()).thenReturn(order);

        service.applyLoanResult("MO1", "LRMO1", "SUCCESS", "LN1", "放款成功");

        var update = capturedUpdate();
        assertTrue(update.getParamNameValuePairs().containsValue("REPAYING"));
        assertTrue(update.getParamNameValuePairs().containsValue("LN1"));
    }

    @Test
    void rejectedResultDoesNotCreateBillOrRestoreStock() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        when(orderQuery.one()).thenReturn(order);

        service.applyLoanResult("MO1", "LRMO1", "REJECTED", null, "风险拒绝");

        assertTrue(capturedUpdate().getParamNameValuePairs().containsValue("LOAN_REJECTED"));
        verify(orderItemMapper, never()).selectList(any(Wrapper.class));
        assertNull(order.getBillNo());
    }

    @Test
    void cancelledOrderIgnoresLateLoanSuccess() {
        MallOrder order = order(OrderStatusEnum.CANCELLED.getCode());
        order.setLoanRequestId("LRMO1");
        when(orderQuery.one()).thenReturn(order);

        service.applyLoanResult("MO1", "LRMO1", "SUCCESS", "LN1", "迟到成功");

        verify(orderMapper, never()).update(isNull(), any());
        verify(orderItemMapper, never()).selectList(any(Wrapper.class));
        assertNull(order.getBillNo());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_CREDIT", "CREDIT_REJECTED", "CREDIT_APPROVED"})
    void allowedInstallmentCancellationUsesConditionalUpdate(String status) {
        MallOrder order = order(status);
        when(orderMapper.selectById(1L)).thenReturn(order);

        assertTrue(service.cancel(1L, "客户取消"));

        assertTrue(capturedUpdate().getParamNameValuePairs().containsValue("CANCELLED"));
        verify(orderItemMapper).selectList(any(Wrapper.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"DISBURSING", "REPAYING"})
    void deliveredOrRepayingOrderCannotUseNormalCancellation(String status) {
        MallOrder order = order(status);
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(orderMapper.update(isNull(), any())).thenReturn(0);

        assertThrows(ServiceException.class, () -> service.cancel(1L, "不允许"));

        verify(orderItemMapper, never()).selectList(any(Wrapper.class));
    }

    @Test
    void approvedCancellationRestoresStockOnceAndBlocksDelivery() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        MallOrderItem item = new MallOrderItem();
        item.setGoodsId(1L);
        item.setQuantity(2);
        when(orderItemMapper.selectList(any(Wrapper.class))).thenReturn(List.of(item));
        when(goodsMapper.lambda()).thenReturn(goodsWrapper);
        when(goodsWrapper.setIncrBy(anyBoolean(), any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.eq(any(), any())).thenReturn(goodsWrapper);
        when(goodsWrapper.update()).thenReturn(true);
        RemoteCreditActionVo closed = new RemoteCreditActionVo();
        closed.setStatus("SUCCESS");
        when(mallCreditService.cancelInstallmentCredit(order)).thenReturn(closed);

        assertTrue(service.cancel(1L, "客户取消"));
        assertTrue(service.cancel(1L, "重复取消"));

        assertEquals("CRMO1", order.getCreditCancelRequestId());
        assertEquals("SUCCESS", order.getCreditCancelStatus());
        verify(goodsWrapper, times(1)).setIncrBy(eq(true), any(), eq(2));
        verify(goodsWrapper, times(1)).update();
        verify(mallCreditService, times(1)).cancelInstallmentCredit(order);
        assertThrows(ServiceException.class, () -> service.deliver(1L));
        verify(mallCreditService, never()).applyInstallmentLoan(any());
    }

    @Test
    void creditCancelFailureRetriesWithSameRequestId() {
        MallOrder order = order(OrderStatusEnum.CREDIT_REJECTED.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        RemoteCreditActionVo closed = new RemoteCreditActionVo();
        closed.setStatus("SUCCESS");
        when(mallCreditService.cancelInstallmentCredit(order))
            .thenThrow(new RuntimeException("timeout"))
            .thenReturn(closed);

        assertTrue(service.cancel(1L, "拒绝后取消"));
        assertEquals("PENDING", order.getCreditCancelStatus());
        assertTrue(service.cancel(1L, "重复取消"));

        assertEquals("CRMO1", order.getCreditCancelRequestId());
        assertEquals("SUCCESS", order.getCreditCancelStatus());
        verify(mallCreditService, times(2)).cancelInstallmentCredit(order);
        verify(goodsMapper, never()).lambda();
    }

    @Test
    void reconcileCreditCancellationsUsesPersistedRequest() {
        MallOrder order = order(OrderStatusEnum.CANCELLED.getCode());
        order.setCreditCancelRequestId("CRMO1");
        order.setCreditCancelStatus("PENDING");
        when(orderMapper.selectList(any(Wrapper.class))).thenReturn(List.of(order));
        RemoteCreditActionVo closed = new RemoteCreditActionVo();
        closed.setStatus("SUCCESS");
        when(mallCreditService.cancelInstallmentCredit(order)).thenReturn(closed);

        assertEquals(1, service.reconcileCreditCancellations(10));

        assertEquals("SUCCESS", order.getCreditCancelStatus());
        assertEquals("CRMO1", order.getCreditCancelRequestId());
        verify(mallCreditService).cancelInstallmentCredit(order);
    }

    @Test
    void reconcileRestoresSuccessfulCreditFactWithoutNewLoanRequest() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(orderQuery.one()).thenReturn(order);
        RemoteLoanApplyVo success = result("SUCCESS");
        success.setBillNo("LN-RECONCILE");
        when(mallCreditService.queryInstallmentLoan(order)).thenReturn(success);

        assertTrue(service.reconcileLoan(1L));

        assertTrue(capturedUpdate().getParamNameValuePairs().containsValue("LN-RECONCILE"));
        verify(mallCreditService, never()).applyInstallmentLoan(any());
    }

    @Test
    void reconcileNotFoundReusesSameRequestId() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(orderQuery.one()).thenReturn(order);
        when(mallCreditService.queryInstallmentLoan(order)).thenReturn(result("NOT_FOUND"));
        when(mallCreditService.applyInstallmentLoan(order)).thenReturn(result("ACCEPTED"));

        assertTrue(service.reconcileLoan(1L));

        assertEquals("LRMO1", order.getLoanRequestId());
        verify(mallCreditService).applyInstallmentLoan(order);
    }

    @Test
    void reconcileRetriesFailedApplyingLoanWithSameRequestId() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(orderQuery.one()).thenReturn(order);
        RemoteLoanApplyVo failed = result("ACCEPTED");
        failed.setBizStatus("APPLYING");
        failed.setProcessStatus("FAIL");
        when(mallCreditService.queryInstallmentLoan(order)).thenReturn(failed);
        when(mallCreditService.applyInstallmentLoan(order)).thenReturn(result("ACCEPTED"));

        assertTrue(service.reconcileLoan(1L));

        verify(mallCreditService).applyInstallmentLoan(order);
    }

    @Test
    void repeatedDeliveryReusesPersistedRequestId() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(orderQuery.one()).thenReturn(order);
        when(mallCreditService.applyInstallmentLoan(order)).thenReturn(result("ACCEPTED"));

        assertTrue(service.deliver(1L));
        assertTrue(service.deliver(1L));

        assertEquals("LRMO1", order.getLoanRequestId());
        verify(mallCreditService, times(2)).applyInstallmentLoan(order);
    }

    @Test
    void repeatedSuccessWithSameBillDoesNotRewriteTerminalState() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setBillNo("LN1");
        when(orderQuery.one()).thenReturn(order);

        service.applyLoanResult("MO1", "LRMO1", "SUCCESS", "LN1", "重复成功");

        verify(orderMapper, never()).update(isNull(), any());
        assertEquals("LN1", order.getBillNo());
    }

    @Test
    void lateIntermediateResultDoesNotMoveRepayingBackwards() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setBillNo("LN1");
        when(orderQuery.one()).thenReturn(order);

        service.applyLoanResult("MO1", "LRMO1", "ACCEPTED", null, "迟到处理中");

        verify(orderMapper, never()).update(isNull(), any());
        assertEquals(OrderStatusEnum.REPAYING.getCode(), order.getStatus());
        assertEquals("LN1", order.getBillNo());
    }

    @Test
    void repeatedReconcileAfterTerminalStateHasNoRemoteSideEffect() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        when(orderMapper.selectById(1L)).thenReturn(order);

        assertTrue(service.reconcileLoan(1L));

        verifyNoInteractions(mallCreditService);
    }

    @Test
    void settledCallbackMovesRepayingOrderToCompletedWithSettledTime() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setBillNo("LN1");
        when(orderQuery.one()).thenReturn(order);
        LocalDateTime settledAt = LocalDateTime.of(2026, 12, 25, 10, 30);
        RemoteInstallmentLoanSettledBo result = new RemoteInstallmentLoanSettledBo();
        result.setOrderNo("MO1");
        result.setBillNo("LN1");
        result.setSettledTime(settledAt);
        result.setMessage("借据已结清");

        service.applyLoanSettled(result);

        assertEquals(OrderStatusEnum.COMPLETED.getCode(), order.getStatus());
        assertEquals(settledAt, order.getFinishTime());
        var update = capturedUpdate();
        assertTrue(update.getParamNameValuePairs().containsValue("COMPLETED"));
        assertTrue(update.getParamNameValuePairs().containsValue(settledAt));
    }

    @Test
    void completedOrderIgnoresRepeatedSettledCallback() {
        MallOrder order = order(OrderStatusEnum.COMPLETED.getCode());
        order.setBillNo("LN1");
        when(orderQuery.one()).thenReturn(order);
        RemoteInstallmentLoanSettledBo result = new RemoteInstallmentLoanSettledBo();
        result.setOrderNo("MO1");
        result.setBillNo("LN1");

        service.applyLoanSettled(result);

        verify(orderMapper, never()).update(isNull(), any());
        assertEquals(OrderStatusEnum.COMPLETED.getCode(), order.getStatus());
    }

    @Test
    void settledCallbackRejectsMismatchedBillOrNonRepayingOrder() {
        MallOrder mismatched = order(OrderStatusEnum.REPAYING.getCode());
        mismatched.setBillNo("LN-OTHER");
        when(orderQuery.one()).thenReturn(mismatched);
        RemoteInstallmentLoanSettledBo result = new RemoteInstallmentLoanSettledBo();
        result.setOrderNo("MO1");
        result.setBillNo("LN1");

        service.applyLoanSettled(result);

        assertEquals(OrderStatusEnum.REPAYING.getCode(), mismatched.getStatus());
        verify(orderMapper, never()).update(isNull(), any());
    }

    @Test
    void reconcileSettlementUsesSettledRepaymentPlanToCompleteOrder() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setBillNo("LN1");
        when(orderMapper.selectById(1L)).thenReturn(order);
        RemoteRepayPlanVo plan = new RemoteRepayPlanVo();
        plan.setBillNo("LN1");
        plan.setLoanStatus("EARLY_SETTLED");
        when(mallCreditService.getInstallmentRepaymentPlan("MO1", 9L)).thenReturn(plan);

        assertTrue(service.reconcileLoan(1L));

        assertEquals(OrderStatusEnum.COMPLETED.getCode(), order.getStatus());
        assertNotNull(order.getFinishTime());
        assertTrue(capturedUpdate().getParamNameValuePairs().containsValue("COMPLETED"));
    }

    @Test
    void reconcileSettlementKeepsActiveRepayingLoanUnchanged() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setBillNo("LN1");
        when(orderMapper.selectById(1L)).thenReturn(order);
        RemoteRepayPlanVo plan = new RemoteRepayPlanVo();
        plan.setBillNo("LN1");
        plan.setLoanStatus("REPAYING");
        when(mallCreditService.getInstallmentRepaymentPlan("MO1", 9L)).thenReturn(plan);

        assertTrue(service.reconcileLoan(1L));

        assertEquals(OrderStatusEnum.REPAYING.getCode(), order.getStatus());
        verify(orderMapper, never()).update(isNull(), any());
    }
}
