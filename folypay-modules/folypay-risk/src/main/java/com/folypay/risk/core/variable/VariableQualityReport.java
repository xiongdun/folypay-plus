package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.util.List;

/**
 * 一次变量版本质量校验的完整结果。
 */
public record VariableQualityReport(
    String variableCode,
    String variableVersion,
    int totalSamples,
    List<VariableDifference> differences,
    BigDecimal nullRate,
    BigDecimal staleRate,
    BigDecimal outlierRate,
    BigDecimal psi,
    List<String> alerts,
    boolean gatePassed
) {
    public VariableQualityReport {
        differences = List.copyOf(differences);
        alerts = List.copyOf(alerts);
    }
}
