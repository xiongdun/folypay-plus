package com.folypay.credit.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.credit.notify.MallNotifyDeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** SnailJob 商城分期回写事件 Outbox 批量补偿入口。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "mallNotifyOutboxJob")
public class MallNotifyOutboxJob {

    private final MallNotifyDeliveryService deliveryService;

    @Value("${credit.mall-notify-outbox-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int count = deliveryService.compensate(batchSize);
        return ExecuteResult.success("商城回写Outbox成功数: " + count);
    }
}
