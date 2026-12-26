package com.folypay.risk.service;

import java.math.BigDecimal;

/** 入模训练样本记录，区分真实观测标签与拒绝推断权重样本。 */
public record WeightedTrainingSample(
    Long sampleId,
    String labelType,
    boolean inferred,
    BigDecimal weight,
    BigDecimal badProbability,
    String inferenceMethod,
    String weightVersion
) {
}
