package com.folypay.risk.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单次模型调用解释：版本、制品、评分等级、原因码、贡献与主要影响变量。
 */
public record ModelEvidenceExplanation(
    Long decisionModelId,
    Long decisionId,
    Long nodeRecordId,
    Integer callSeq,
    Long modelId,
    Long modelVersionId,
    String modelCode,
    String modelVersion,
    String artifactHash,
    String engineVersion,
    String serviceVersion,
    BigDecimal score,
    String grade,
    List<String> reasonCodes,
    List<ModelContributionExplanation> contributions,
    List<String> topInfluentialVariables,
    int missingContributionCount,
    String modelStatus,
    String degradeCode,
    Long costTime
) {
    public ModelEvidenceExplanation {
        reasonCodes = reasonCodes == null ? List.of() : List.copyOf(reasonCodes);
        contributions = contributions == null ? List.of() : List.copyOf(contributions);
        topInfluentialVariables = topInfluentialVariables == null ? List.of() : List.copyOf(topInfluentialVariables);
    }
}
