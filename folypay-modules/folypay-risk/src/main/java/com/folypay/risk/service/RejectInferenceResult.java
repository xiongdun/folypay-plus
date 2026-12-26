package com.folypay.risk.service;

import com.folypay.risk.domain.RiskSampleLabel;

import java.math.BigDecimal;

/** 单个拒绝样本推断结果，保留独立拒绝推断标签与权重版本。 */
public record RejectInferenceResult(
    Long sampleId,
    String method,
    String weightVersion,
    BigDecimal weight,
    BigDecimal inferredBadRate,
    RiskSampleLabel label
) {
}
