package com.folypay.risk.service;

import java.math.BigDecimal;

/** 报告中的单组样本效果：观测样本与推断样本分别计算。 */
public record RejectInferenceGroupMetrics(
    int sampleCount,
    int goodCount,
    int badCount,
    BigDecimal badRate,
    BigDecimal weightedBadRate,
    BigDecimal averageWeight
) {
}
