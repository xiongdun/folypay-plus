package com.folypay.credit.notify;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
    private final MallNotifyDeliveryService deliveryService;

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
        enqueueAndDispatch(CreditOutboxEventServiceImpl.MALL_CREDIT_RESULT,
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
        String loanKey = StringUtils.isNotBlank(apply.getApplyNo())
            ? apply.getApplyNo() : String.valueOf(apply.getLoanApplyId());
        enqueueAndDispatch(CreditOutboxEventServiceImpl.MALL_LOAN_RESULT,
            apply.getPartnerReqNo(), loanKey + ":" + result, bo);
    }

    /**
     * 回写借据结清事实。只推进对应还款中订单，不从结清通知推导资金或核销结论。
     */
    public void notifyLoanSettled(LoanContract contract, RepayApply apply) {
        if (contract == null || StringUtils.isBlank(contract.getBillNo())) {
            return;
        }
        String orderNo = StringUtils.blankToDefault(contract.getPartnerReqNo(),
            apply == null ? null : apply.getPartnerReqNo());
        if (StringUtils.isBlank(orderNo)) {
            return;
        }
        RemoteInstallmentLoanSettledBo bo = new RemoteInstallmentLoanSettledBo();
        bo.setOrderNo(orderNo);
        bo.setBillNo(contract.getBillNo());
        bo.setSettledTime(contract.getSettleTime());
        bo.setMessage("借据已结清");
        enqueueAndDispatch(CreditOutboxEventServiceImpl.MALL_LOAN_SETTLED,
            orderNo, contract.getBillNo() + ":SETTLED", bo);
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
        enqueueAndDispatch(CreditOutboxEventServiceImpl.MALL_DOWN_PAYMENT_RESULT,
            payment.getMallOrderNo(), payment.getPaymentNo() + ":" + payment.getStatus(), bo);
    }

    /** Outbox 落库与业务同事务，提交后立即尝试投递一次，失败保留给补偿作业。 */
    private void enqueueAndDispatch(String eventType, String orderNo, String eventKey, Object payload) {
        CreditOutboxEvent event = outboxService.enqueueMallNotify(eventType, orderNo, eventKey, payload);
        Long outboxId = event == null ? null : event.getOutboxId();
        if (outboxId == null) {
            return;
        }
        Runnable task = () -> {
            try {
                deliveryService.dispatchById(outboxId);
            } catch (RuntimeException exception) {
                log.warn("商城回写事件提交后立即投递失败,outboxId={}", outboxId, exception);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

}
