package com.folypay.risk.core.variable;

import org.springframework.stereotype.Component;

/**
 * 上线门禁：任何批准的离在线、质量或漂移护栏越界均阻止发布。
 */
@Component
public class VariableQualityReleaseGate {

    public void assertAllowed(VariableQualityReport report) {
        if (report == null) {
            throw new IllegalArgumentException("变量质量报告不能为空");
        }
        if (!report.gatePassed()) {
            throw new VariableQualityGateException(report);
        }
    }
}
