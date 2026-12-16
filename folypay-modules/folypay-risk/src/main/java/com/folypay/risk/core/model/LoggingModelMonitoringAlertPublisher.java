package com.folypay.risk.core.model;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 模型监控告警日志适配器；告警只触发评估，不自动变更在线版本。 */
@Slf4j
@Component
public class LoggingModelMonitoringAlertPublisher implements ModelMonitoringAlertPublisher {
    @Override
    public void publish(ModelMonitoringReport report) {
        log.warn("模型监控告警，需创建评估任务: modelVersionId={}, alerts={}, report={}",
            report.modelVersionId(), report.alerts(), report);
    }
}
