package com.folypay.risk.core.decision;

import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;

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
    List<String> reasonCodes,
    List<RemoteRiskDisposition> dispositions,
    RemoteRiskSuggestion suggestion
) {
    public RiskAssessment {
        reasonCodes = reasonCodes == null ? List.of() : List.copyOf(reasonCodes);
        dispositions = dispositions == null ? List.of() : List.copyOf(dispositions);
        if (suggestion == null && (suggestAmount != null || suggestRate != null || riskGrade != null)) {
            RemoteRiskSuggestion built = new RemoteRiskSuggestion();
            built.setAmount(suggestAmount);
            built.setRate(suggestRate);
            built.setRiskGrade(riskGrade);
            suggestion = built;
        }
    }

    public RiskAssessment(DecisionOutcome outcome, BigDecimal riskScore, BigDecimal fraudScore,
                          String riskGrade, BigDecimal suggestAmount, BigDecimal suggestRate,
                          List<String> reasonCodes) {
        this(outcome, riskScore, fraudScore, riskGrade, suggestAmount, suggestRate, reasonCodes,
            List.of(), null);
    }
}
