package com.folypay.risk.core.model;

import java.math.BigDecimal;
import java.util.List;

/** 模型稳定性、输入质量和成熟效果监控窗口及批准门禁。 */
public record ModelMonitoringWindow(
    Long modelVersionId,
    List<BigDecimal> baselineScores,
    List<ModelPerformanceObservation> currentObservations,
    BigDecimal maxPsi,
    BigDecimal maxMissingRate,
    BigDecimal minAuc,
    BigDecimal minKs,
    BigDecimal maxCalibrationError
) {
    public ModelMonitoringWindow {
        baselineScores = baselineScores == null ? List.of() : List.copyOf(baselineScores);
        currentObservations = currentObservations == null ? List.of() : List.copyOf(currentObservations);
    }
}
