package com.folypay.risk.job;

import cn.hutool.core.convert.Convert;
import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.core.model.ModelMonitoringReport;
import com.folypay.risk.core.model.ModelMonitoringWindow;
import com.folypay.risk.service.ModelMonitoringService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** SnailJob 模型监控入口，固定窗口由调度参数传入，不自动改变模型版本。 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskModelMonitoringJob")
public class RiskModelMonitoringJob {
    private final ModelMonitoringService monitoringService;
    private final JsonMapper jsonMapper;

    /** 执行模型分布、质量和成熟效果监控。 */
    public ExecuteResult jobExecute(JobArgs jobArgs) {
        try {
            ModelMonitoringWindow window = jsonMapper.readValue(Convert.toStr(jobArgs.getJobParams()),
                ModelMonitoringWindow.class);
            ModelMonitoringReport report = monitoringService.monitor(window);
            return report.alerts().isEmpty() ? ExecuteResult.success("模型监控护栏通过")
                : ExecuteResult.failure("模型监控告警及评估任务: " + report.alerts());
        } catch (RuntimeException exception) {
            return ExecuteResult.failure("模型监控任务参数或执行异常: " + exception.getMessage());
        }
    }
}
