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
    List<String> differences
) {
    public ModelReplayResultVo {
        differences = differences == null ? List.of() : List.copyOf(differences);
    }
}
