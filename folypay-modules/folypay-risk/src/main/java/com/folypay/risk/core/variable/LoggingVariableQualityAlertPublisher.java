package com.folypay.risk.core.variable;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 使用现有日志监控链路输出变量质量告警，不引入新告警框架。
 */
@Slf4j
@Component
public class LoggingVariableQualityAlertPublisher implements VariableQualityAlertPublisher {

    @Override
    public void publish(VariableQualityReport report) {
        log.warn("变量质量告警 variable={} version={} alerts={} differences={}", report.variableCode(),
            report.variableVersion(), report.alerts(), report.differences().size());
    }
}
