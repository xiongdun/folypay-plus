package com.folypay.risk.job;

import cn.hutool.core.convert.Convert;
import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.service.IRiskReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * SnailJob 补件超时关闭入口。
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskReviewTimeoutJob")
public class RiskReviewTimeoutJob {

    private final IRiskReviewService reviewService;

    /** 按可配置批大小关闭到期补件任务。 */
    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int limit = Math.max(1, Math.min(Convert.toInt(jobArgs.getJobParams(), 100), 1000));
        int closed = reviewService.closeExpiredSupplements(LocalDateTime.now(), limit);
        return ExecuteResult.success("超时补件任务数: " + closed);
    }
}
