package com.folypay.risk.core.variable;

/**
 * 变量版本质量门禁失败。
 */
public class VariableQualityGateException extends RuntimeException {

    private final transient VariableQualityReport report;

    public VariableQualityGateException(VariableQualityReport report) {
        super("变量质量门禁未通过: " + report.variableCode() + ':' + report.variableVersion() + ' '
            + report.alerts());
        this.report = report;
    }

    public VariableQualityReport getReport() {
        return report;
    }
}
