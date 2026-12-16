package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 一个变量版本的离在线质量校验输入。
 */
public record VariableQualityBatch(
    String variableCode,
    String variableVersion,
    List<VariableQualitySample> samples,
    List<BigDecimal> baselineDistribution,
    List<BigDecimal> currentDistribution,
    VariableQualityPolicy policy,
    Instant evaluationTime
) {
    public VariableQualityBatch {
        if (variableCode == null || variableCode.isBlank() || variableVersion == null || variableVersion.isBlank()
            || policy == null || evaluationTime == null) {
            throw new IllegalArgumentException("质量批次变量、版本、护栏和评估时点不能为空");
        }
        samples = samples == null ? List.of() : List.copyOf(samples);
        baselineDistribution = baselineDistribution == null ? List.of() : List.copyOf(baselineDistribution);
        currentDistribution = currentDistribution == null ? List.of() : List.copyOf(currentDistribution);
    }
}
