package com.folypay.risk.service;

import com.folypay.risk.core.model.ModelMonitoringAlertPublisher;
import com.folypay.risk.core.model.ModelMonitoringCalculator;
import com.folypay.risk.core.model.ModelMonitoringReport;
import com.folypay.risk.core.model.ModelMonitoringWindow;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/** 模型分布、输入质量、稳定性和成熟效果监控服务。 */
@Service
@RequiredArgsConstructor
public class ModelMonitoringService {

    private final ModelMonitoringCalculator calculator;
    private final ModelMonitoringAlertPublisher alertPublisher;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

    /** 计算固定窗口，越界时发布告警并要求评估，不自动晋级或退役版本。 */
    public ModelMonitoringReport monitor(ModelMonitoringWindow window) {
        ModelMonitoringReport report = calculator.calculate(window);
        if (!report.alerts().isEmpty()) {
            alertPublisher.publish(report);
        }
        if (operationalMetrics != null) {
            operationalMetrics.recordModelMonitoring(report);
        }
        return report;
    }
}
