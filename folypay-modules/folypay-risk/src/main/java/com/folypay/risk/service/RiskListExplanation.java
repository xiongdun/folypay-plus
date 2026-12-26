package com.folypay.risk.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 单笔名单动作解释：命中来源与明细、评分等级、权重版本和触发动作。
 */
public record RiskListExplanation(
    String subjectType,
    String subjectHash,
    LocalDateTime decisionTime,
    String productType,
    Long featureId,
    String scoringVersion,
    RiskListScoreResult.ScoreWeights scoringWeights,
    String listLevel,
    BigDecimal rawScore,
    Integer tier1HitCount,
    Integer tier2HitCount,
    Integer tier3HitCount,
    Integer recentHitDays,
    String maxSeverity,
    List<String> actions,
    String primaryAction,
    boolean rejectCandidate,
    boolean allowHardReject,
    String reason,
    String evidenceVersion,
    List<ListHitExplanation> hits
) {
}
