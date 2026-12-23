package com.folypay.mall.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.mall.purchase.service.PurchaseOutboxDispatcher;
import com.folypay.mall.purchase.service.PurchaseProcessLifecycleService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 商城流程可靠命令补偿入口。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "mallPurchaseOutboxJob")
public class MallPurchaseOutboxJob {

    private final PurchaseOutboxDispatcher dispatcher;

    @Value("${mall.purchase.outbox-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int count = dispatcher.dispatchPending(batchSize);
        return ExecuteResult.success("商城成交流程Outbox投递数: " + count);
    }
}
