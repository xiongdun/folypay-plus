package com.folypay.mall.integration.foal.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.service.FoalMasterDataSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;

/** FOAL 主数据增量同步入口，窗口重叠配合外部标识保证幂等。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "foalMasterDataSyncJob")
public class FoalMasterDataSyncJob {

    private final FoalMasterDataSyncService syncService;
    private final FoalIntegrationProperties properties;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        if (!properties.isEnabled()) {
            return ExecuteResult.success("FOAL disabled");
        }
        Instant to = Instant.now();
        int completed = 0;
        for (String type : java.util.List.of("PRODUCT", "STORE", "DISTRIBUTOR")) {
            Instant from = to.minus(java.time.Duration.ofDays(1));
            try {
                FoalModels.SyncSnapshot snapshot = syncService.cachedSnapshot(type);
                from = snapshot.lastSuccessTime().toInstant(ZoneOffset.UTC).minus(java.time.Duration.ofMinutes(5));
            } catch (RuntimeException ignored) {
                // 首次同步使用有界回溯窗口。
            }
            syncService.synchronize(type, from, to);
            completed++;
        }
        return ExecuteResult.success("FOAL master data synced=" + completed);
    }
}
