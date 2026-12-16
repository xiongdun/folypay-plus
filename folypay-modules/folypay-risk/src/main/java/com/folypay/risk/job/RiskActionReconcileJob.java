package com.folypay.risk.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.event.RiskActionApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** SnailJob 风险处置超时对账与同号重试入口。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskActionReconcileJob")
public class RiskActionReconcileJob {

    private final RiskActionApplicationService actionService;

    @Value("${risk.action.reconcile-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        return ExecuteResult.success("风险处置恢复记录数: " + actionService.recover(batchSize));
    }
}
