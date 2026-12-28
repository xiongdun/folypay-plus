package com.folypay.risk.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.service.DecisionApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 异步风险决策恢复任务：扫描待执行、可重试失败或滞留处理中的决策继续执行。
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskDecisionRecoveryJob")
public class RiskDecisionRecoveryJob {

    private final DecisionApplicationService decisionApplicationService;

    @Value("${risk.decision.recovery-batch-size:50}")
    private int batchSize = 50;

    @jakarta.annotation.PostConstruct
    void validateBatchSize() {
        if (batchSize <= 0) {
            throw new IllegalStateException("risk.decision.recovery-batch-size必须大于0");
        }
    }

    /**
     * 执行恢复批次。
     *
     * @param jobArgs 调度参数
     * @return 执行结果
     */
    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int recovered = decisionApplicationService.recoverPending(batchSize);
        return ExecuteResult.success("风险决策恢复执行数: " + recovered);
    }
}
