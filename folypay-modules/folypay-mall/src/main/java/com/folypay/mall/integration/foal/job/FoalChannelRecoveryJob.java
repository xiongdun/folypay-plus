package com.folypay.mall.integration.foal.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.service.FoalChannelService;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** SnailJob 悬挂建单/交车查单和通知 Outbox 补偿入口。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "foalChannelRecoveryJob")
public class FoalChannelRecoveryJob {

    private final FoalChannelService channelService;
    private final FoalOutboxService outboxService;
    private final FoalIntegrationProperties properties;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        if (!properties.isEnabled()) {
            return ExecuteResult.success("FOAL disabled");
        }
        int recovered = channelService.recoverPending(properties.getReconcile().getBatchSize());
        int notified = outboxService.dispatch(properties.getReconcile().getBatchSize());
        return ExecuteResult.success("FOAL recovered=" + recovered + ", notified=" + notified);
    }
}
