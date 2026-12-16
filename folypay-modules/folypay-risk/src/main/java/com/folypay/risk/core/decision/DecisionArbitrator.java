package com.folypay.risk.core.decision;

import com.folypay.risk.domain.RiskDecision;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 将纯策略计算结果裁决为决策主记录字段。
 */
@Component
@RequiredArgsConstructor
public class DecisionArbitrator {

    private final DecisionStateMapper stateMapper;
    private final JsonMapper jsonMapper;

    /**
     * 映射状态、评分、原因码、版本与风险建议。
     *
     * @param context 决策上下文
     */
    public void arbitrate(DecisionContext context) {
        RiskAssessment assessment = context.getAssessment();
        if (assessment == null || context.getVersion() == null) {
            throw new IllegalStateException("策略结果或固定版本未准备完成");
        }
        RiskDecision decision = context.getDecision();
        DecisionState state = stateMapper.map(assessment.outcome());
        decision.setProcessStatus(state.processStatus());
        decision.setRiskResult(state.riskResult());
        decision.setFinalFlag(state.finalFlag());
        decision.setRiskScore(assessment.riskScore());
        decision.setFraudScore(assessment.fraudScore());
        decision.setRiskLevel(assessment.riskGrade());
        decision.setReasonCodes(jsonMapper.writeValueAsString(assessment.reasonCodes()));
        decision.setSuggestAmount(assessment.suggestAmount());
        decision.setSuggestInterestRate(assessment.suggestRate());
        DecisionVersion version = context.getVersion();
        decision.setStrategyVersion(version.strategyVersion());
        decision.setReleaseId(version.releaseId());
        decision.setVariableSetVersion(version.variableSetVersion());
        decision.setOfflineDataVersion(version.offlineDataVersion());
        decision.setEngineVersion(version.engineVersion());
        decision.setRuleArtifactHash(version.ruleArtifactVersion());
    }
}
