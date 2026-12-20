package com.folypay.mall.store.service;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** SnailJob 门店交付原请求查单补偿入口。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "storeDeliveryReconcileJob")
public class StoreDeliveryReconcileJob {
    private final StoreDeliveryService deliveryService;

    @Value("${mall.store.reconcile-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        return ExecuteResult.success("完成门店交付补偿数: " + deliveryService.recoverPending(batchSize));
    }
}
