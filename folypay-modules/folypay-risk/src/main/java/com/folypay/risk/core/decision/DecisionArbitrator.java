package com.folypay.risk.core.decision;

import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.core.strategy.StageAssessment;
import com.folypay.risk.core.strategy.StrategyArtifactDegradeException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        decision.setLatencyBudgetMs(context.getLatencyBudgetMs());
        if (assessment.outcome() == DecisionOutcome.WAITING_DATA) {
            String reason = context.getVariableResolutionReason();
            if (reason == null || reason.isBlank()) {
                reason = assessment.reasonCodes().isEmpty() ? "WAITING_DATA" : assessment.reasonCodes().getFirst();
            }
            decision.setWaitReason(reason.length() > 64 ? reason.substring(0, 64) : reason);
        } else {
            decision.setWaitReason("");
        }
        RemoteRiskSuggestion suggestion = assessment.suggestion();
        if (suggestion == null && (assessment.suggestAmount() != null || assessment.suggestRate() != null)) {
            suggestion = new RemoteRiskSuggestion();
            suggestion.setAmount(assessment.suggestAmount());
            suggestion.setRate(assessment.suggestRate());
            suggestion.setRiskGrade(assessment.riskGrade());
        }
        decision.setSuggestAmount(suggestion != null && suggestion.getAmount() != null
            ? suggestion.getAmount() : assessment.suggestAmount());
        decision.setSuggestInterestRate(suggestion != null && suggestion.getRate() != null
            ? suggestion.getRate() : assessment.suggestRate());
        if (suggestion != null) {
            decision.setSuggestTerm(suggestion.getTerm());
            decision.setSuggestCatRate(suggestion.getCatRate());
            decision.setSuggestDownPaymentRate(suggestion.getDownPaymentRate());
            decision.setSuggestDownPaymentAmount(suggestion.getDownPaymentAmount());
            decision.setEarliestDisburseTime(suggestion.getEarliestDisburseTime());
        }
        List<StageAssessment> stageAssessments = context.getStageAssessments().isEmpty()
            ? assessment.stages() : context.getStageAssessments();
        if (!assessment.dispositions().isEmpty() || suggestion != null || !stageAssessments.isEmpty()) {
            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("dispositions", List.copyOf(assessment.dispositions()));
            envelope.put("suggestion", suggestion);
            if (!stageAssessments.isEmpty()) {
                envelope.put("stages", stageAssessments.stream().map(StageAssessment::toMap).toList());
            }
            decision.setDispositionJson(jsonMapper.writeValueAsString(envelope));
        }
        if (context.getRequest() != null) {
            if (decision.getOriginalDecisionId() == null && context.getRequest().getOriginalDecisionId() != null) {
                decision.setOriginalDecisionId(context.getRequest().getOriginalDecisionId());
            }
            if (context.getRequest().getDecisionDomain() != null
                && !context.getRequest().getDecisionDomain().isBlank()) {
                decision.setDecisionDomain(context.getRequest().getDecisionDomain());
            }
        }
        StrategyArtifactDegradeException artifactDegrade = context.getArtifactDegrade();
        if (artifactDegrade != null) {
            decision.setDegradeCode(artifactDegrade.degradeCode());
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("degradePath", artifactDegrade.degradePath());
            detail.put("stage", "STRATEGY_ARTIFACT");
            detail.put("strategyVersion", artifactDegrade.strategyVersion());
            detail.put("releaseId", artifactDegrade.releaseId());
            detail.put("artifactHash", artifactDegrade.artifactHash());
            detail.put("reason", artifactDegrade.getMessage());
            decision.setDegradeDetail(jsonMapper.writeValueAsString(detail));
        } else {
            List<RiskDecisionNode> degradedNodes = context.getStrategyNodes().stream()
                .filter(node -> node.getDegradeCode() != null && !node.getDegradeCode().isBlank()).toList();
            if (!degradedNodes.isEmpty()) {
                decision.setDegradeCode(degradedNodes.getFirst().getDegradeCode());
                decision.setDegradeDetail(jsonMapper.writeValueAsString(degradedNodes.stream().map(node -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("nodeId", node.getNodeId());
                    item.put("degradeCode", node.getDegradeCode());
                    item.put("degradeSource", node.getDegradeSource());
                    item.put("impactScope", node.getImpactScope());
                    return item;
                }).toList()));
            }
        }
        DecisionVersion version = context.getVersion();
        decision.setStrategyVersion(version.strategyVersion());
        decision.setReleaseId(version.releaseId());
        decision.setVariableSetVersion(version.variableSetVersion());
        decision.setOfflineDataVersion(version.offlineDataVersion());
        decision.setEngineVersion(version.engineVersion());
        decision.setRuleArtifactHash(version.ruleArtifactVersion());
    }
}
