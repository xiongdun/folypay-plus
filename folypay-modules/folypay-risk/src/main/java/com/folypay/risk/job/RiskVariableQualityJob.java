package com.folypay.risk.job;

import cn.hutool.core.convert.Convert;
import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.core.variable.VariableQualityAlertPublisher;
import com.folypay.risk.core.variable.VariableQualityBatch;
import com.folypay.risk.core.variable.VariableQualityCalculator;
import com.folypay.risk.core.variable.VariableQualityReport;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import com.folypay.risk.service.VariableQualityReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * SnailJob 变量质量校验任务，批次由调度参数传入，计算与告警可独立离线测试。
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskVariableQualityJob")
public class RiskVariableQualityJob {

    private final VariableQualityCalculator calculator;
    private final VariableQualityAlertPublisher alertPublisher;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

    @Autowired(required = false)
    private VariableQualityReportService reportService;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        try {
            VariableQualityBatch batch = jsonMapper.readValue(Convert.toStr(jobArgs.getJobParams()),
                VariableQualityBatch.class);
            VariableQualityReport report = execute(batch);
            return report.gatePassed() ? ExecuteResult.success("变量质量校验通过")
                : ExecuteResult.failure("变量质量护栏越界: " + report.alerts());
        } catch (RuntimeException exception) {
            return ExecuteResult.failure("变量质量任务参数或执行异常: " + exception.getMessage());
        }
    }

    /**
     * 计算一个固定批次，越界时只发布监控告警，不自动修改变量版本。
     */
    public VariableQualityReport execute(VariableQualityBatch batch) {
        VariableQualityReport report = reportService != null ? reportService.evaluate(batch)
            : calculator.evaluate(batch);
        if (reportService == null && !report.alerts().isEmpty()) {
            alertPublisher.publish(report);
        }
        if (operationalMetrics != null) {
            operationalMetrics.recordVariableQuality(report);
        }
        return report;
    }
}
