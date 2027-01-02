package com.folypay.credit.notify;

import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** 商城用信 Outbox 分阶段事件键测试。 */
@ExtendWith(MockitoExtension.class)
class MallNotifyServiceTest {

    @Mock
    private ICreditOutboxEventService outboxService;
    @Mock
    private MallNotifyDeliveryService deliveryService;

    @Test
    void rejectedAndSuccessResultsUseDifferentEventKeys() {
        MallNotifyService service = new MallNotifyService(outboxService, deliveryService);
        LoanApply apply = new LoanApply();
        apply.setApplyNo("LA1");
        apply.setPartnerReqNo("MO1");
        apply.setLoanRequestId("LRMO1");

        service.notifyLoanResult(apply, null, "REJECTED", "风险拒绝");
        service.notifyLoanResult(apply, "LN1", "SUCCESS", "放款成功");

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> payloads = ArgumentCaptor.forClass(Object.class);
        verify(outboxService, times(2)).enqueueMallNotify(
            eq(CreditOutboxEventServiceImpl.MALL_LOAN_RESULT), eq("MO1"), keys.capture(), payloads.capture());
        assertEquals(List.of("LA1:REJECTED", "LA1:SUCCESS"), keys.getAllValues());
        assertEquals("LRMO1", ((RemoteInstallmentLoanResultBo) payloads.getAllValues().get(0)).getLoanRequestId());
        assertEquals("LA1", ((RemoteInstallmentLoanResultBo) payloads.getAllValues().get(0)).getApplyNo());
    }

    @Test
    void loanResultEventKeyFitsOutboxRequestIdColumnWithLongLoanRequestId() {
        MallNotifyService service = new MallNotifyService(outboxService, deliveryService);
        LoanApply apply = new LoanApply();
        apply.setApplyNo("LA2139016358148001794");
        apply.setPartnerReqNo("MSF0FD306680D7823EF4E588CE");
        apply.setLoanRequestId("delivery-66ee8e83-f1b4-4e51-880d-43333a3c8aab");

        service.notifyLoanResult(apply, "LN1", "SUCCESS", "放款成功");

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(outboxService).enqueueMallNotify(
            eq(CreditOutboxEventServiceImpl.MALL_LOAN_RESULT), eq("MSF0FD306680D7823EF4E588CE"),
            key.capture(), org.mockito.ArgumentMatchers.any());
        assertEquals("LA2139016358148001794:SUCCESS", key.getValue());
        org.junit.jupiter.api.Assertions.assertTrue(
            ("MSF0FD306680D7823EF4E588CE:" + key.getValue()).length() <= 64);
    }

    @Test
    void downPaymentIntermediateAndFinalResultsCarryStablePaymentAttemptIdentity() {
        MallNotifyService service = new MallNotifyService(outboxService, deliveryService);
        CreditPaymentOrder payment = new CreditPaymentOrder();
        payment.setMallOrderNo("MO-DP");
        payment.setPaymentNo("DP-PAY-1");
        payment.setCustomerId(77L);
        payment.setPaymentType("DOWN_PAYMENT");
        payment.setStatus("WAIT_PAY");
        payment.setFinalFlag("N");
        payment.setAmount(new java.math.BigDecimal("200.00"));
        payment.setCurrency("MXN");
        payment.setChannel("OXXO");
        payment.setReferenceNo("REF-1");
        service.notifyDownPaymentResult(payment);

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> payloads = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueueMallNotify(eq(CreditOutboxEventServiceImpl.MALL_DOWN_PAYMENT_RESULT),
            eq("MO-DP"), keys.capture(), payloads.capture());
        assertEquals("DP-PAY-1:WAIT_PAY", keys.getValue());
        RemoteInstallmentDownPaymentResultBo payload =
            (RemoteInstallmentDownPaymentResultBo) payloads.getValue();
        assertEquals("WAIT_PAY", payload.getResult());
        assertEquals("N", payload.getFinalFlag());
        assertEquals("REF-1", payload.getReferenceNo());
        assertEquals(77L, payload.getCustomerId());
    }

    @Test
    void loanSettledUsesStableBillEventKey() {
        MallNotifyService service = new MallNotifyService(outboxService, deliveryService);
        LoanContract contract = new LoanContract();
        contract.setBillNo("LN1");
        contract.setPartnerReqNo("MO1");
        LocalDateTime settledAt = LocalDateTime.of(2026, 12, 25, 10, 30);
        contract.setSettleTime(settledAt);
        RepayApply apply = new RepayApply();
        apply.setPartnerReqNo("MO1");

        service.notifyLoanSettled(contract, apply);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueueMallNotify(
            eq(CreditOutboxEventServiceImpl.MALL_LOAN_SETTLED), eq("MO1"), eq("LN1:SETTLED"), payload.capture());
        RemoteInstallmentLoanSettledBo bo = (RemoteInstallmentLoanSettledBo) payload.getValue();
        assertEquals("MO1", bo.getOrderNo());
        assertEquals("LN1", bo.getBillNo());
        assertEquals(settledAt, bo.getSettledTime());
    }

    @Test
    void downPaymentResultDispatchesEnqueuedEventImmediately() {
        MallNotifyService service = new MallNotifyService(outboxService, deliveryService);
        com.folypay.credit.domain.CreditOutboxEvent event = new com.folypay.credit.domain.CreditOutboxEvent();
        event.setOutboxId(88L);
        org.mockito.Mockito.when(outboxService.enqueueMallNotify(
                eq(CreditOutboxEventServiceImpl.MALL_DOWN_PAYMENT_RESULT), eq("MO-DP"), eq("DP-PAY-1:SUCCESS"),
                org.mockito.ArgumentMatchers.any()))
            .thenReturn(event);
        CreditPaymentOrder payment = new CreditPaymentOrder();
        payment.setMallOrderNo("MO-DP");
        payment.setPaymentNo("DP-PAY-1");
        payment.setStatus("SUCCESS");
        payment.setAmount(new java.math.BigDecimal("200.00"));
        payment.setCurrency("MXN");

        service.notifyDownPaymentResult(payment);

        verify(deliveryService).dispatchById(88L);
    }
}
