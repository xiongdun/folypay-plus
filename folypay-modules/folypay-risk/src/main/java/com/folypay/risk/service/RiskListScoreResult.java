package com.folypay.risk.service;

import com.folypay.risk.domain.RiskListFeatureWide;

/**
 * 名单评分结果，包含宽表快照与版本化评分明细。
 */
public record RiskListScoreResult(
    RiskListFeatureWide feature,
    String scoringVersion,
    String listLevel,
    ScoreWeights weights
) {
    public record ScoreWeights(
        String version,
        java.math.BigDecimal institutionWeight,
        java.math.BigDecimal severityWeight,
        java.math.BigDecimal recencyWeight,
        java.math.BigDecimal productWeight,
        int halfLifeDays,
        java.math.BigDecimal levelAMax,
        java.math.BigDecimal levelBMax,
        java.math.BigDecimal levelCMax,
        java.math.BigDecimal levelDMax
    ) {
    }
}
