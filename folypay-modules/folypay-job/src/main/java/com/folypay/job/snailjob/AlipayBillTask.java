package com.folypay.job.snailjob;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.common.log.SnailJobLog;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.job.entity.BillDTO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * DAG工作流任务-模拟支付宝账单任务
 * <a href="https://juejin.cn/post/7487860254114644019"></a>
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Component
@JobExecutor(name = "alipayBillTask")
public class AlipayBillTask {

    /**
     * job execute
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public ExecuteResult jobExecute(JobArgs jobArgs) throws InterruptedException {
        BillDTO billDTO = new BillDTO();
        billDTO.setBillId(23456789L);
        billDTO.setBillChannel("alipay");
        // 设置清算日期
        String settlementDate = (String) jobArgs.getWfContext().get("settlementDate");
        if (StringUtils.equals(settlementDate, "sysdate")) {
            settlementDate = DateUtil.today();
        }
        billDTO.setBillDate(settlementDate);
        billDTO.setBillAmount(new BigDecimal("2345.67"));
        // 把billDTO对象放入上下文进行传递
        jobArgs.appendContext("alipay", JsonUtils.toJsonString(billDTO));
        SnailJobLog.REMOTE.info("上下文: {}", jobArgs.getWfContext());
        return ExecuteResult.success(billDTO);
    }

}
