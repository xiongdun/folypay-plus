package com.folypay.risk.core.decision;

import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.core.strategy.StageAssessment;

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
    RemoteRiskSuggestion suggestion,
    List<StageAssessment> stages
) {
    public RiskAssessment {
        reasonCodes = reasonCodes == null ? List.of() : List.copyOf(reasonCodes);
        dispositions = dispositions == null ? List.of() : List.copyOf(dispositions);
        stages = stages == null ? List.of() : List.copyOf(stages);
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
                          List<String> reasonCodes, List<RemoteRiskDisposition> dispositions,
                          RemoteRiskSuggestion suggestion) {
        this(outcome, riskScore, fraudScore, riskGrade, suggestAmount, suggestRate, reasonCodes,
            dispositions, suggestion, List.of());
    }

    public RiskAssessment(DecisionOutcome outcome, BigDecimal riskScore, BigDecimal fraudScore,
                          String riskGrade, BigDecimal suggestAmount, BigDecimal suggestRate,
                          List<String> reasonCodes) {
        this(outcome, riskScore, fraudScore, riskGrade, suggestAmount, suggestRate, reasonCodes,
            List.of(), null, List.of());
    }
}
