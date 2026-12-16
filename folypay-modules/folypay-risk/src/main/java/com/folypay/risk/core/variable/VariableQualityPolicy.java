package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * 变量版本批准的质量护栏。
 */
public record VariableQualityPolicy(
    BigDecimal consistencyTolerance,
    Duration maxFreshness,
    BigDecimal maxNullRate,
    BigDecimal maxOutlierRate,
    BigDecimal maxPsi,
    BigDecimal minimumValue,
    BigDecimal maximumValue
) {
    public VariableQualityPolicy {
        if (consistencyTolerance == null || consistencyTolerance.signum() < 0 || maxFreshness == null
            || maxFreshness.isNegative() || maxNullRate == null || !rate(maxNullRate)
            || maxOutlierRate == null || !rate(maxOutlierRate) || maxPsi == null || maxPsi.signum() < 0) {
            throw new IllegalArgumentException("变量质量护栏非法");
        }
        if (minimumValue != null && maximumValue != null && minimumValue.compareTo(maximumValue) > 0) {
            throw new IllegalArgumentException("异常值下界不能大于上界");
        }
    }

    private static boolean rate(BigDecimal value) {
        return value.signum() >= 0 && value.compareTo(BigDecimal.ONE) <= 0;
    }
}
