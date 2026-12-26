package com.folypay.risk.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.service.RiskOutboxDispatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** SnailJob 风险 Outbox 可靠投递入口。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskOutboxPublishJob")
public class RiskOutboxPublishJob {

    private final RiskOutboxDispatchService dispatchService;

    @Value("${risk.outbox.dispatch-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        RiskOutboxDispatchService.OutboxDispatchResult result = dispatchService.dispatchDue(LocalDateTime.now(), batchSize);
        return ExecuteResult.success("Outbox投递成功=" + result.delivered() + ",失败=" + result.failed()
            + ",死信=" + result.dead() + ",重启恢复=" + result.recovered());
    }
}
