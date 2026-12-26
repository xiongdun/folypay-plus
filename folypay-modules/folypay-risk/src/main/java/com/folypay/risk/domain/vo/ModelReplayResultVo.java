package com.folypay.risk.domain.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单个历史模型调用的回放比对结果。
 */
public record ModelReplayResultVo(
    String modelCode,
    String modelVersion,
    String artifactHash,
    BigDecimal originalScore,
    BigDecimal replayedScore,
    String originalRiskLevel,
    String replayedRiskLevel,
    boolean consistent,
    List<String> differences,
    String originalContributionsJson,
    String replayedContributionsJson
) {
    public ModelReplayResultVo {
        differences = differences == null ? List.of() : List.copyOf(differences);
    }

    public ModelReplayResultVo(String modelCode, String modelVersion, String artifactHash,
                               BigDecimal originalScore, BigDecimal replayedScore, String originalRiskLevel,
                               String replayedRiskLevel, boolean consistent, List<String> differences) {
        this(modelCode, modelVersion, artifactHash, originalScore, replayedScore, originalRiskLevel,
            replayedRiskLevel, consistent, differences, null, null);
    }
}
