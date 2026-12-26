package com.folypay.risk.core.model;

import java.math.BigDecimal;

/** 模型挑战者实验单臂（冠军或挑战者）调用量与成熟表现指标。 */
public record ModelChallengerArmMetrics(
    String arm,
    Long modelVersionId,
    long callCount,
    long matureCount,
    long goodCount,
    long badCount,
    BigDecimal badRate,
    BigDecimal auc,
    BigDecimal ks
) {
}
