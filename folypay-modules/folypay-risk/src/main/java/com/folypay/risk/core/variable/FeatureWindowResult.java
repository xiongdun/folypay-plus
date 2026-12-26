package com.folypay.risk.core.variable;

import com.folypay.risk.domain.RiskFeatureFact;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 窗口聚合结果，包含数量、趋势、稳定性、日均值与基线偏离度。
 */
public record FeatureWindowResult(
    BigDecimal value,
    long count,
    BigDecimal sum,
    BigDecimal avgPerDay,
    BigDecimal baselineValue,
    BigDecimal deviationRate,
    BigDecimal trend,
    BigDecimal stability,
    LocalDateTime windowStart,
    LocalDateTime windowEnd,
    List<RiskFeatureFact> facts
) {
    public FeatureWindowResult {
        facts = facts == null ? List.of() : List.copyOf(facts);
    }
}
