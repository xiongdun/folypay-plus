package com.folypay.risk.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.service.IRiskSampleLabelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** SnailJob 样本标签成熟任务，只处理表现期已结束且时点校验通过的最新标签。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskSampleLabelMaturityJob")
public class RiskSampleLabelMaturityJob {
    private final IRiskSampleLabelService sampleLabelService;

    /** 执行到期标签成熟。 */
    public ExecuteResult jobExecute(JobArgs jobArgs) {
        int matured = sampleLabelService.matureDue(LocalDateTime.now());
        return ExecuteResult.success("成熟标签数: " + matured);
    }
}
