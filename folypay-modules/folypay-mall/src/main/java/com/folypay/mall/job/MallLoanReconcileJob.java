package com.folypay.mall.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.mall.service.IMallOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * SnailJob 分期用信主动对账入口，只查询或按原请求号恢复同一用信事实。
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "mallLoanReconcileJob")
public class MallLoanReconcileJob {

    private final IMallOrderService orderService;

    @Value("${mall.installment.reconcile-batch-size:100}")
    private int batchSize;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int count = orderService.reconcileLoans(batchSize);
        int cancelCount = orderService.reconcileCreditCancellations(batchSize);
        return ExecuteResult.success("完成分期用信对账订单数: " + count + ", 完成信贷取消关闭订单数: " + cancelCount);
    }
}
