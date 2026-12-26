package com.folypay.risk.service;

import java.math.BigDecimal;

/**
 * 分月名单 Lift 结果。
 */
public record MonthlyLift(
    String month,
    int hitMatureCount,
    int nonHitMatureCount,
    BigDecimal hitBadRate,
    BigDecimal nonHitBadRate,
    BigDecimal lift
) {
}
