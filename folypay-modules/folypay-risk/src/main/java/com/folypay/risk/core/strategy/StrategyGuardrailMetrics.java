package com.folypay.risk.core.strategy;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 灰度观察指标，比例字段使用0至1的小数。
 */
public record StrategyGuardrailMetrics(
    @NotNull(message = "样本数不能为空") @Min(value = 0, message = "样本数不能小于0") Long sampleCount,
    @NotNull(message = "通过率不能为空") @DecimalMin(value = "0.0") @DecimalMax(value = "1.0") BigDecimal passRate,
    @NotNull(message = "错误率不能为空") @DecimalMin(value = "0.0") @DecimalMax(value = "1.0") BigDecimal errorRate,
    @NotNull(message = "P99时延不能为空") @Min(value = 0, message = "P99时延不能小于0") Long p99LatencyMillis,
    @DecimalMin(value = "0.0") @DecimalMax(value = "1.0") BigDecimal hitRate
) {
    public StrategyGuardrailMetrics(Long sampleCount, BigDecimal passRate, BigDecimal errorRate,
                                    Long p99LatencyMillis) {
        this(sampleCount, passRate, errorRate, p99LatencyMillis, null);
    }
}
