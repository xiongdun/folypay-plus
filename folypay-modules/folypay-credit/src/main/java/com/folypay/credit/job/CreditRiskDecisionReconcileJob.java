package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.service.impl.CreditRiskDecisionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * SnailJob 风险结果恢复对账入口，仅查询原决策，不重复作出业务决策。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "creditRiskDecisionReconcileJob")
public class CreditRiskDecisionReconcileJob {

    private final CreditRiskDecisionService decisionService;

    @Value("${credit.risk.reconcile-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int count = decisionService.reconcile(batchSize);
        return ExecuteResult.success("恢复风险结果数: " + count);
    }
}
