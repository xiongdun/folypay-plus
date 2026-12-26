package com.folypay.risk.job;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.service.IRiskSampleLabelService;
import com.folypay.risk.service.RiskSampleLabelCalculationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** SnailJob 样本标签自动计算与成熟任务，处理表现期已结束且时点校验通过的最新标签。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskSampleLabelMaturityJob")
public class RiskSampleLabelMaturityJob {
    private final IRiskSampleLabelService sampleLabelService;

    @Autowired(required = false)
    private RiskSampleLabelCalculationService calculationService;

    /** 执行标签自动计算与到期成熟。 */
    public ExecuteResult jobExecute(JobArgs jobArgs) {
        LocalDateTime now = LocalDateTime.now();
        if (calculationService != null) {
            int calculated = calculationService.calculateAndMature(now, 200);
            return ExecuteResult.success("标签计算与成熟数: " + calculated);
        }
        int matured = sampleLabelService.matureDue(now);
        return ExecuteResult.success("成熟标签数: " + matured);
    }
}
