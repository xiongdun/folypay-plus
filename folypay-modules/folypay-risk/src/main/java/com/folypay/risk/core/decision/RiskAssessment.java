package com.folypay.risk.core.decision;

import java.math.BigDecimal;
import java.util.List;

/**
 * 风险策略的纯计算结果，不包含任何信贷执行动作。
 */
public record RiskAssessment(
    DecisionOutcome outcome,
    BigDecimal riskScore,
    BigDecimal fraudScore,
    String riskGrade,
    BigDecimal suggestAmount,
    BigDecimal suggestRate,
    List<String> reasonCodes
) {
    public RiskAssessment {
        reasonCodes = reasonCodes == null ? List.of() : List.copyOf(reasonCodes);
    }
}
