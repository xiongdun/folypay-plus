package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.IPaymentCallbackService;
import com.folypay.credit.service.IPaymentReconciliationService;
import com.folypay.credit.service.PaymentMonitoringService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 原交易查单、通知本地恢复和已批准差异恢复的统一有限批次入口。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "creditPaymentRecoveryJob")
public class PaymentRecoveryJob {

    private final IPaymentApplicationService paymentApplicationService;
    private final IPaymentCallbackService callbackService;
    private final IPaymentReconciliationService reconciliationService;
    private final PaymentMonitoringService monitoringService;
    private final CreditPaymentProperties properties;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int batch = Math.max(1, properties.getRecoveryBatchSize());
        int orders = paymentApplicationService.recoverDue(batch);
        int events = callbackService.recoverPendingEvents(batch);
        int approved = reconciliationService.recoverApprovedDiffs(batch);
        monitoringService.scan();
        return ExecuteResult.success("支付原交易恢复数:" + orders + ",通知恢复数:" + events
            + ",已批准差异恢复数:" + approved);
    }
}
