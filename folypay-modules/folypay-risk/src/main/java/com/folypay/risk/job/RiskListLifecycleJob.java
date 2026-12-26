package com.folypay.risk.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.service.RiskListLifecycleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * SnailJob 名单生命周期任务：自动过期到达失效时间的观察/挑战/临时名单。
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskListLifecycleJob")
public class RiskListLifecycleJob {

    private final RiskListLifecycleService lifecycleService;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        try {
            int expired = lifecycleService.expireOverdue(LocalDateTime.now());
            return ExecuteResult.success("名单自动过期完成:" + expired);
        } catch (RuntimeException exception) {
            return ExecuteResult.failure("名单自动过期失败: " + exception.getMessage());
        }
    }
}
