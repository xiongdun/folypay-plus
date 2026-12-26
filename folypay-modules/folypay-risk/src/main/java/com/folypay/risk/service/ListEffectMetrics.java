package com.folypay.risk.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 名单效果评估结果：坏账率、Lift、误杀率、净收益与分月 Lift。
 */
public record ListEffectMetrics(
    int totalSamples,
    int excludedSamples,
    int matureSamples,
    int hitMatureSamples,
    int nonHitMatureSamples,
    BigDecimal hitBadRate,
    BigDecimal nonHitBadRate,
    BigDecimal lift,
    BigDecimal falsePositiveRate,
    BigDecimal avoidedLoss,
    BigDecimal lostRevenue,
    BigDecimal queryCost,
    BigDecimal netBenefit,
    List<MonthlyLift> monthlyLift
) {
    public ListEffectMetrics {
        monthlyLift = monthlyLift == null ? List.of() : List.copyOf(monthlyLift);
    }
}
