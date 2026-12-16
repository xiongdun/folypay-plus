package com.folypay.risk.domain.vo;

import java.util.List;

/**
 * 变量下游影响查询结果。
 */
public record RiskVariableImpactVo(
    String variableCode,
    List<RiskVariableDependencyVo> affectedNodes,
    List<RiskVariableLineageVo> affectedLineages
) {

    public RiskVariableImpactVo {
        affectedNodes = affectedNodes == null ? List.of() : List.copyOf(affectedNodes);
        affectedLineages = affectedLineages == null ? List.of() : List.copyOf(affectedLineages);
    }
}
