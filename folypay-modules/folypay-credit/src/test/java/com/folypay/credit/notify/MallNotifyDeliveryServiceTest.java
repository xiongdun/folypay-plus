package com.folypay.credit.notify;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 商城分期回写事件投递与恢复测试。 */
@ExtendWith(MockitoExtension.class)
class MallNotifyDeliveryServiceTest {

    @Mock
    private ICreditOutboxEventService outboxService;
    @Mock
    private RemoteMallService remoteMallService;

    private final JsonMapper jsonMapper = new JsonMapper();
    private MallNotifyDeliveryService deliveryService;

    @BeforeEach
    void setup() throws Exception {
        deliveryService = new MallNotifyDeliveryService(outboxService, jsonMapper);
        Field field = MallNotifyDeliveryService.class.getDeclaredField("remoteMallService");
        field.setAccessible(true);
        field.set(deliveryService, remoteMallService);
    }

    @Test
    void shouldDispatchCreditResultAndComplete() {
        CreditOutboxEvent event = creditEvent(1L, "MO1", "APPROVED");
        when(outboxService.listPendingMall(100)).thenReturn(List.of(event));

        assertEquals(1, deliveryService.compensate(100));

        verify(remoteMallService).notifyCreditResult(any(RemoteInstallmentCreditResultBo.class));
        verify(outboxService).markCompleted(1L);
        verify(outboxService, never()).markRetry(anyLong(), anyString());
    }

    @Test
    void shouldRetryWhenDispatchFails() {
        CreditOutboxEvent event = creditEvent(1L, "MO1", "APPROVED");
        when(outboxService.listPendingMall(100)).thenReturn(List.of(event));
        doThrow(new RuntimeException("dubbo timeout")).when(remoteMallService).notifyCreditResult(any());

        assertEquals(0, deliveryService.compensate(100));

        verify(outboxService).markRetry(eq(1L), contains("dubbo timeout"));
        verify(outboxService, never()).markCompleted(1L);
    }

    @Test
    void shouldDispatchLoanResultAndComplete() {
        com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo bo =
            new com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo();
        bo.setOrderNo("MO1");
        bo.setLoanRequestId("LRMO1");
        bo.setResult("SUCCESS");
        bo.setBillNo("LN1");
        String payload = jsonMapper.writeValueAsString(bo);
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(2L);
        event.setEventType(CreditOutboxEventServiceImpl.MALL_LOAN_RESULT);
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        when(outboxService.listPendingMall(100)).thenReturn(List.of(event));

        assertEquals(1, deliveryService.compensate(100));

        verify(remoteMallService).notifyLoanResult(any(
            com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo.class));
        verify(outboxService).markCompleted(2L);
    }

    @Test
    void shouldDispatchDownPaymentResultAndComplete() {
        com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo bo =
            new com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo();
        bo.setOrderNo("MO1");
        bo.setPaymentNo("DP1");
        bo.setResult("SUCCESS");
        bo.setFinalFlag("Y");
        bo.setAmount(new java.math.BigDecimal("200.00"));
        bo.setCurrency("MXN");
        String payload = jsonMapper.writeValueAsString(bo);
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(3L);
        event.setEventType(CreditOutboxEventServiceImpl.MALL_DOWN_PAYMENT_RESULT);
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        when(outboxService.listPendingMall(100)).thenReturn(List.of(event));

        assertEquals(1, deliveryService.compensate(100));

        verify(remoteMallService).notifyDownPaymentResult(any(
            com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo.class));
        verify(outboxService).markCompleted(3L);
    }

    @Test
    void shouldDispatchLoanSettledResultAndComplete() {
        com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo bo =
            new com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo();
        bo.setOrderNo("MO1");
        bo.setBillNo("LN1");
        bo.setSettledTime(java.time.LocalDateTime.of(2026, 12, 25, 10, 30));
        String payload = jsonMapper.writeValueAsString(bo);
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(6L);
        event.setEventType(CreditOutboxEventServiceImpl.MALL_LOAN_SETTLED);
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        when(outboxService.listPendingMall(100)).thenReturn(List.of(event));

        assertEquals(1, deliveryService.compensate(100));

        verify(remoteMallService).notifyLoanSettled(any(
            com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo.class));
        verify(outboxService).markCompleted(6L);
    }

    @Test
    void shouldDispatchSinglePendingEventById() {
        com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo bo =
            new com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo();
        bo.setOrderNo("MO1");
        bo.setPaymentNo("DP1");
        bo.setResult("SUCCESS");
        bo.setFinalFlag("Y");
        bo.setAmount(new java.math.BigDecimal("200.00"));
        bo.setCurrency("MXN");
        String payload = jsonMapper.writeValueAsString(bo);
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(4L);
        event.setEventType(CreditOutboxEventServiceImpl.MALL_DOWN_PAYMENT_RESULT);
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        event.setPublishStatus("PENDING");
        when(outboxService.queryById(4L)).thenReturn(event);

        assertEquals(true, deliveryService.dispatchById(4L));

        verify(remoteMallService).notifyDownPaymentResult(any(
            com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo.class));
        verify(outboxService).markCompleted(4L);
    }

    @Test
    void shouldSkipAlreadyCompletedEventOnImmediateDispatch() {
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(5L);
        event.setPublishStatus("COMPLETED");
        when(outboxService.queryById(5L)).thenReturn(event);

        assertEquals(false, deliveryService.dispatchById(5L));

        verify(remoteMallService, never()).notifyDownPaymentResult(any());
        verify(remoteMallService, never()).notifyLoanResult(any());
    }

    private CreditOutboxEvent creditEvent(Long id, String orderNo, String result) {
        RemoteInstallmentCreditResultBo bo = new RemoteInstallmentCreditResultBo();
        bo.setOrderNo(orderNo);
        bo.setApplyNo("CA1");
        bo.setCreditContractNo("CC1");
        bo.setResult(result);
        String payload = jsonMapper.writeValueAsString(bo);
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(id);
        event.setEventId("MALL:" + orderNo + ":" + CreditOutboxEventServiceImpl.MALL_CREDIT_RESULT);
        event.setEventType(CreditOutboxEventServiceImpl.MALL_CREDIT_RESULT);
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        return event;
    }
}
