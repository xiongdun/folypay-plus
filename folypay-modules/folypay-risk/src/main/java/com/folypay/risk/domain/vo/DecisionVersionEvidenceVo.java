package com.folypay.risk.domain.vo;

import java.util.List;

/**
 * 决策固定的策略、变量、离线数据、引擎和各模型版本。
 */
public record DecisionVersionEvidenceVo(
    Long strategyId,
    String strategyVersion,
    Long releaseId,
    Long variableSetId,
    String variableSetVersion,
    String offlineDataVersion,
    String engineVersion,
    String ruleArtifactHash,
    List<ModelVersionEvidenceVo> models
) {
    public DecisionVersionEvidenceVo {
        models = models == null ? List.of() : List.copyOf(models);
    }
}
