package com.folypay.risk.core.variable;

import java.time.Instant;

/**
 * 同一观察点的离在线变量样本。
 */
public record VariableQualitySample(
    String sampleId,
    Object onlineValue,
    Object offlineValue,
    Instant eventTime,
    Instant onlineAvailableTime,
    Instant offlineAvailableTime
) {
    public VariableQualitySample {
        if (sampleId == null || sampleId.isBlank() || eventTime == null) {
            throw new IllegalArgumentException("质量样本编号和业务时点不能为空");
        }
    }
}
