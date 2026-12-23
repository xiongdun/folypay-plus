package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.service.IdentityCallbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** ChromaLive已持久化回跳的有限批次补偿；只按原供应商会话查单。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "creditIdentityCallbackRecoveryJob")
public class IdentityCallbackRecoveryJob {
    private final IdentityCallbackService callbackService;

    @Value("${credit.identity.callback-recovery-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        return ExecuteResult.success("恢复身份回跳事件数: " + callbackService.recoverPending(batchSize));
    }
}
