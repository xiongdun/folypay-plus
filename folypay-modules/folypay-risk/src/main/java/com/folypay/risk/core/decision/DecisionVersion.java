package com.folypay.risk.core.decision;

/**
 * 单次决策固定使用的版本指针。
 */
public record DecisionVersion(
    String strategyVersion,
    Long releaseId,
    String variableSetVersion,
    String offlineDataVersion,
    String engineVersion,
    String ruleArtifactVersion
) {
}
