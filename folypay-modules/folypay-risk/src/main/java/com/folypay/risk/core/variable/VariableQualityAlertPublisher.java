package com.folypay.risk.core.variable;

/**
 * 变量质量告警输出端口。
 */
@FunctionalInterface
public interface VariableQualityAlertPublisher {

    void publish(VariableQualityReport report);
}
