package com.folypay.credit.notify;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 分期授信/用信结果回写商城服务。
 *
 * 仅在本地事务提交后回调 mall, 失败只记日志不影响信贷本地事务;
 * mall 侧按订单号幂等回写, 重复投递不重复变更状态。
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Slf4j
@Service
public class MallNotifyService {

    @DubboReference(check = false)
    private RemoteMallService remoteMallService;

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
        afterCommit(() -> doNotifyCredit(bo));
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
        bo.setBillNo(billNo);
        bo.setResult(result);
        bo.setMessage(message);
        afterCommit(() -> doNotifyLoan(bo));
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private void doNotifyCredit(RemoteInstallmentCreditResultBo bo) {
        try {
            remoteMallService.notifyCreditResult(bo);
        } catch (RuntimeException exception) {
            log.warn("分期授信结果回写商城失败,orderNo={},result={}", bo.getOrderNo(), bo.getResult(), exception);
        }
    }

    private void doNotifyLoan(RemoteInstallmentLoanResultBo bo) {
        try {
            remoteMallService.notifyLoanResult(bo);
        } catch (RuntimeException exception) {
            log.warn("分期用信结果回写商城失败,orderNo={},result={}", bo.getOrderNo(), bo.getResult(), exception);
        }
    }

}
