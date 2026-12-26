package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.service.ICreditBehaviorEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * SnailJob 行为事件保留期清理任务。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "creditBehaviorRetentionJob")
public class CreditBehaviorRetentionJob {

    private final ICreditBehaviorEventService behaviorEventService;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        try {
            int cleaned = behaviorEventService.cleanupExpired(LocalDateTime.now());
            return ExecuteResult.success("行为事件清理完成:" + cleaned);
        } catch (RuntimeException exception) {
            return ExecuteResult.failure("行为事件清理失败: " + exception.getMessage());
        }
    }
}
