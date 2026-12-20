package com.folypay.credit.notify;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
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

}
