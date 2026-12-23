package com.folypay.credit.notify;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 分期授信/用信结果回写商城事件入队。
 *
 * 在信贷结果确定的同一本地事务内写入 Outbox, 由 SnailJob 作业异步投递至 mall;
 * 重复入队受 Outbox 唯一约束拦截, 投递由 {@link MallNotifyDeliveryService} 幂等重试。
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MallNotifyService {

    private final ICreditOutboxEventService outboxService;

    /**
     * 回写分期授信结果(通过/拒绝)
     */
    public void notifyCreditResult(CreditApply apply, String contractNo, String result, String rejectReason) {
        if (StringUtils.isBlank(apply.getMallOrderNo())) {
            return;
        }
        RemoteInstallmentCreditResultBo bo = new RemoteInstallmentCreditResultBo();
        bo.setOrderNo(apply.getMallOrderNo());
        bo.setApplyNo(apply.getApplyNo());
        bo.setCreditContractNo(contractNo);
        bo.setResult(result);
        bo.setRejectReason(rejectReason);
        outboxService.enqueueMallNotify(CreditOutboxEventServiceImpl.MALL_CREDIT_RESULT,
            apply.getMallOrderNo(), apply.getApplyNo() + ":" + result, bo);
    }

    /**
     * 回写分期用信(放款)结果(成功/失败)
     */
    public void notifyLoanResult(LoanApply apply, String billNo, String result, String message) {
        if (StringUtils.isBlank(apply.getPartnerReqNo())) {
            return;
        }
        RemoteInstallmentLoanResultBo bo = new RemoteInstallmentLoanResultBo();
        bo.setOrderNo(apply.getPartnerReqNo());
        bo.setLoanRequestId(apply.getLoanRequestId());
        bo.setApplyNo(apply.getApplyNo());
        bo.setBillNo(billNo);
        bo.setResult(result);
        bo.setMessage(message);
        outboxService.enqueueMallNotify(CreditOutboxEventServiceImpl.MALL_LOAN_RESULT,
            apply.getPartnerReqNo(), apply.getLoanRequestId() + ":" + result, bo);
    }

    /**
     * 回写首付受理/未知/终态事实。状态和支付单一同入队，旧状态不得被误当作最终成功。
     */
    public void notifyDownPaymentResult(CreditPaymentOrder payment) {
        if (payment == null || StringUtils.isBlank(payment.getMallOrderNo())) {
            return;
        }
        RemoteInstallmentDownPaymentResultBo bo = new RemoteInstallmentDownPaymentResultBo();
        bo.setOrderNo(payment.getMallOrderNo());
        bo.setCustomerId(payment.getCustomerId());
        bo.setPaymentNo(payment.getPaymentNo());
        bo.setBusinessRequestNo(payment.getBusinessRequestNo());
        bo.setResult(payment.getStatus());
        bo.setFinalFlag(payment.getFinalFlag());
        bo.setAmount(payment.getAmount());
        bo.setCurrency(payment.getCurrency());
        bo.setReceivedAmount(payment.getReceivedAmount());
        bo.setFeeAmount(payment.getFeeAmount());
        bo.setTaxAmount(payment.getTaxAmount());
        bo.setChannel(payment.getChannel());
        bo.setChannelTradeNo(payment.getChannelTradeNo());
        bo.setReferenceNo(payment.getReferenceNo());
        bo.setPayUrl(payment.getPayUrl());
        bo.setPaymentInstruction(payment.getPaymentInstruction());
        bo.setValidUntil(payment.getValidUntil());
        bo.setPaidTime(payment.getFinalTime());
        bo.setMessage(StringUtils.blankToDefault(payment.getFailureMessage(), payment.getFailureCode()));
        outboxService.enqueueMallNotify(CreditOutboxEventServiceImpl.MALL_DOWN_PAYMENT_RESULT,
            payment.getMallOrderNo(), payment.getPaymentNo() + ":" + payment.getStatus(), bo);
    }

}
