package com.folypay.risk.core.model;

import com.folypay.risk.domain.RiskModelMonitorSnapshot;

/** 自动监控执行结果：本次报告与幂等保存的窗口快照。 */
public record ModelMonitoringExecution(
    ModelMonitoringReport report,
    RiskModelMonitorSnapshot snapshot
) {
}
