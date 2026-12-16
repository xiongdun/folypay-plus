package com.folypay.risk.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.service.DecisionArchiveService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * SnailJob 决策证据归档入口，调度配置只需指定风险归档任务。
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskDecisionArchiveJob")
public class RiskDecisionArchiveJob {

    private final DecisionArchiveService archiveService;

    /** 执行一个可配置批次的到期归档。 */
    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int archived = archiveService.archiveExpired(LocalDateTime.now());
        return ExecuteResult.success("归档决策数: " + archived);
    }
}
