package com.folypay.risk.domain.vo;

import java.util.List;

/**
 * 变量下游影响查询结果。
 */
public record RiskVariableImpactVo(
    String variableCode,
    List<RiskVariableDependencyVo> affectedNodes,
    List<RiskVariableLineageVo> affectedLineages,
    List<RiskVariableDependencyVo> downstreamVariables,
    List<RiskVariableDependencyVo> variableSets,
    List<RiskVariableDependencyVo> strategies,
    List<RiskVariableDependencyVo> models
) {

    public RiskVariableImpactVo(String variableCode, List<RiskVariableDependencyVo> affectedNodes,
                                List<RiskVariableLineageVo> affectedLineages) {
        this(variableCode, affectedNodes, affectedLineages, List.of(), List.of(), List.of(), List.of());
    }

    public RiskVariableImpactVo {
        affectedNodes = affectedNodes == null ? List.of() : List.copyOf(affectedNodes);
        affectedLineages = affectedLineages == null ? List.of() : List.copyOf(affectedLineages);
        downstreamVariables = downstreamVariables == null ? List.of() : List.copyOf(downstreamVariables);
        variableSets = variableSets == null ? List.of() : List.copyOf(variableSets);
        strategies = strategies == null ? List.of() : List.copyOf(strategies);
        models = models == null ? List.of() : List.copyOf(models);
    }
}
