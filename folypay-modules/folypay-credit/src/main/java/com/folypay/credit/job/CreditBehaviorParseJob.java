package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.service.ICreditBehaviorParseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * SnailJob 行为文件解析与到期清理任务，只输出处理条数，不输出文件内容。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "creditBehaviorParseJob")
public class CreditBehaviorParseJob {

    private final ICreditBehaviorParseService behaviorParseService;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        try {
            int parsed = behaviorParseService.parsePending(50);
            int cleaned = behaviorParseService.cleanupExpired(LocalDateTime.now());
            return ExecuteResult.success("行为文件解析完成:parsed=" + parsed + ",cleaned=" + cleaned);
        } catch (RuntimeException exception) {
            return ExecuteResult.failure("行为文件解析任务失败: " + exception.getMessage());
        }
    }
}
