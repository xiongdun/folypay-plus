package com.folypay.risk.domain.vo;

import java.util.List;

/**
 * 变量版本下线影响清单。
 */
public record RiskVariableRetireImpactVo(
    String variableCode,
    String variableVersion,
    Long variableVersionId,
    List<RiskVariableDependencyVo> downstreamVariables,
    List<RiskVariableDependencyVo> variableSets,
    List<RiskVariableDependencyVo> strategies,
    List<RiskVariableDependencyVo> models,
    List<String> blockers,
    boolean safeToRetire
) {
    public RiskVariableRetireImpactVo {
        downstreamVariables = downstreamVariables == null ? List.of() : List.copyOf(downstreamVariables);
        variableSets = variableSets == null ? List.of() : List.copyOf(variableSets);
        strategies = strategies == null ? List.of() : List.copyOf(strategies);
        models = models == null ? List.of() : List.copyOf(models);
        blockers = blockers == null ? List.of() : List.copyOf(blockers);
    }
}
