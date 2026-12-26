package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 首批核心变量离线计算结果。
 */
public record CoreVariableOfflineResult(
    String variableCode,
    String variableVersion,
    Object value,
    long count,
    BigDecimal avgPerDay,
    BigDecimal baselineValue,
    BigDecimal deviationRate,
    BigDecimal trend,
    BigDecimal stability,
    LocalDateTime windowStart,
    LocalDateTime windowEnd,
    String qualityStatus,
    String missingReason
) {
}
