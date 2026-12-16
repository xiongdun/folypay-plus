package com.folypay.risk.core.evidence;

/**
 * 历史模型制品及执行所需固定元数据。
 */
public record HistoricalModelArtifact(
    String modelType,
    String variableSetCode,
    String variableSetVersion,
    String artifactContent,
    String engineVersion,
    boolean approved
) {
}
