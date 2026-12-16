package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.service.impl.CreditRiskDecisionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * SnailJob 风险决策 Outbox 补偿入口。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "creditRiskOutboxJob")
public class CreditRiskOutboxJob {

    private final CreditRiskDecisionService decisionService;

    @Value("${credit.risk.outbox-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int count = decisionService.compensate(batchSize);
        return ExecuteResult.success("风险决策Outbox补偿批次数: " + count);
    }
}
