package com.folypay.risk.domain.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 创建相似变量时的复用候选提示。
 */
public record RiskVariableSimilarHintVo(
    String variableCode,
    String variableName,
    String businessDefinition,
    String sourceType,
    String sourceCode,
    String currentVersion,
    String calcLogic,
    BigDecimal similarityScore,
    List<String> matchReasons
) {
    public RiskVariableSimilarHintVo {
        matchReasons = matchReasons == null ? List.of() : List.copyOf(matchReasons);
    }
}
