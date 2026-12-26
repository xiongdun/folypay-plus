package com.folypay.risk.core.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 模型监控自动取值窗口：按模型版本、观察窗口与基线窗口从调用证据和成熟标签汇总指标。
 */
public record ModelMonitoringAutoWindow(
    Long modelVersionId,
    String windowType,
    LocalDateTime windowStart,
    LocalDateTime windowEnd,
    LocalDateTime baselineStart,
    LocalDateTime baselineEnd,
    List<BigDecimal> baselineScores,
    BigDecimal maxPsi,
    BigDecimal maxMissingRate,
    BigDecimal minAuc,
    BigDecimal minKs,
    BigDecimal maxCalibrationError
) {

    public ModelMonitoringAutoWindow {
        baselineScores = baselineScores == null ? List.of() : List.copyOf(baselineScores);
    }
}
