package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.service.impl.CreditRiskEventDeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** SnailJob 贷后风险事件 Outbox 批量补偿入口。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "creditRiskEventOutboxJob")
public class CreditRiskEventOutboxJob {

    private final CreditRiskEventDeliveryService deliveryService;

    @Value("${credit.risk.event-outbox-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int count = deliveryService.compensate(batchSize);
        return ExecuteResult.success("贷后事件Outbox成功回执数: " + count);
    }
}
