package com.folypay.risk.service;

import java.math.BigDecimal;
import java.util.List;

/** 拒绝推断验证报告：观测样本效果与推断样本效果分列。 */
public record RejectInferenceReport(
    RejectInferenceGroupMetrics observed,
    RejectInferenceGroupMetrics inferred,
    BigDecimal combinedWeightedBadRate,
    List<String> inferenceMethods,
    List<String> weightVersions
) {
}
