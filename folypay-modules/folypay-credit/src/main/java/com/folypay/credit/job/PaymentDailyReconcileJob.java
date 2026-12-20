package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import com.folypay.credit.service.IPaymentReconciliationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** 按批准业务时区拉取上一业务日的渠道对账快照，批量异常不影响其他范围。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "creditPaymentDailyReconcileJob")
public class PaymentDailyReconcileJob {

    private final IPaymentReconciliationService reconciliationService;
    private final CreditPaymentProperties properties;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        LocalDate businessDate = LocalDate.now(properties.zoneId()).minusDays(1);
        int count = reconciliationService.reconcileDaily(businessDate);
        return ExecuteResult.success("完成支付每日对账范围数:" + count + ",业务日:" + businessDate);
    }
}
