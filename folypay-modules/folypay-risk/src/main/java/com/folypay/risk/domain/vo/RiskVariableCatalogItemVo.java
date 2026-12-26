package com.folypay.risk.domain.vo;

import java.util.List;

/**
 * 变量目录检索结果项。
 */
public record RiskVariableCatalogItemVo(
    Long variableId,
    String variableCode,
    String variableName,
    String businessDefinition,
    String dataType,
    String unit,
    String sourceType,
    String sourceCode,
    String currentVersion,
    String variableStatus,
    String sensitiveLevel,
    List<String> tags,
    String remark
) {
    public RiskVariableCatalogItemVo {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
