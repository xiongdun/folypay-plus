package com.folypay.risk.core.model;

/** 模型监控告警输出端口。 */
@FunctionalInterface
public interface ModelMonitoringAlertPublisher {
    /** 发布包含评估任务标记的模型监控告警。 */
    void publish(ModelMonitoringReport report);
}
