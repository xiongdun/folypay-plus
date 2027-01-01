package com.folypay.risk.core.decision;

import com.folypay.risk.api.domain.RemoteRiskDecisionVersion;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.enums.FinalFlag;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 内部决策实体到远程契约的防腐转换。
 */
@Component
@RequiredArgsConstructor
public class DecisionResponseMapper {

    private final JsonMapper jsonMapper;

    /**
     * 转换决策摘要，不暴露内部实体。
     *
     * @param decision 内部决策实体
     * @return 远程决策结果，实体为空时返回 null
     */
    public RemoteRiskDecisionVo toRemote(RiskDecision decision) {
        if (decision == null) {
            return null;
        }
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setDecisionId(decision.getDecisionId());
        response.setRequestId(decision.getRequestId());
        response.setProcessStatus(decision.getProcessStatus());
        response.setRiskResult(decision.getRiskResult() == null || decision.getRiskResult().isBlank()
            ? null : decision.getRiskResult());
        response.setFinalFlag(FinalFlag.Y.getCode().equals(decision.getFinalFlag()));
        response.setRiskScore(decision.getRiskScore());
        response.setFraudScore(decision.getFraudScore());
        response.setRiskGrade(decision.getRiskLevel());
        response.setSuggestAmount(decision.getSuggestAmount());
        response.setSuggestRate(decision.getSuggestInterestRate());
        response.setOriginalDecisionId(decision.getOriginalDecisionId());
        response.setReasonCodes(parseReasonCodes(decision.getReasonCodes()));
        if (decision.getDispositionJson() != null && !decision.getDispositionJson().isBlank()) {
            StoredDisposition stored = jsonMapper.readValue(decision.getDispositionJson(), StoredDisposition.class);
            if (stored.dispositions() != null) {
                response.setDispositions(stored.dispositions());
            }
            response.setSuggestion(stored.suggestion());
            if (stored.stages() != null && !stored.stages().isEmpty()) {
                response.getExtensions().put("stageVerdicts", stored.stages());
            }
        }
        if (response.getSuggestion() == null && (decision.getSuggestAmount() != null
            || decision.getSuggestInterestRate() != null || decision.getSuggestTerm() != null
            || decision.getSuggestCatRate() != null || decision.getSuggestDownPaymentRate() != null
            || decision.getSuggestDownPaymentAmount() != null || decision.getEarliestDisburseTime() != null)) {
            RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
            suggestion.setAmount(decision.getSuggestAmount());
            suggestion.setRate(decision.getSuggestInterestRate());
            suggestion.setTerm(decision.getSuggestTerm());
            suggestion.setCatRate(decision.getSuggestCatRate());
            suggestion.setDownPaymentRate(decision.getSuggestDownPaymentRate());
            suggestion.setDownPaymentAmount(decision.getSuggestDownPaymentAmount());
            suggestion.setEarliestDisburseTime(decision.getEarliestDisburseTime());
            suggestion.setRiskGrade(decision.getRiskLevel());
            suggestion.setCurrency(decision.getCurrency());
            response.setSuggestion(suggestion);
        }
        response.setDegradeCode(decision.getDegradeCode());
        response.setTotalCostMs(decision.getCostTime());
        response.setLatencyBudgetMs(decision.getLatencyBudgetMs());
        response.setWaitReason(decision.getWaitReason());
        response.getExtensions().put("sceneCode", decision.getSceneCode());
        response.getExtensions().put("attemptNo", decision.getAttemptNo());
        response.getExtensions().put("errorCode", decision.getErrorCode());
        if (decision.getDecisionDomain() != null && !decision.getDecisionDomain().isBlank()) {
            response.getExtensions().put("decisionDomain", decision.getDecisionDomain());
        }
        response.setVersions(toRemoteVersion(decision));
        return response;
    }

    private record StoredDisposition(List<RemoteRiskDisposition> dispositions, RemoteRiskSuggestion suggestion,
                                     List<java.util.Map<String, Object>> stages) {
    }

    private List<String> parseReasonCodes(String reasonCodes) {
        if (reasonCodes == null || reasonCodes.isBlank()) {
            return List.of();
        }
        return jsonMapper.readValue(reasonCodes, new TypeReference<>() {
        });
    }

    private RemoteRiskDecisionVersion toRemoteVersion(RiskDecision decision) {
        RemoteRiskDecisionVersion version = new RemoteRiskDecisionVersion();
        version.setStrategyVersion(decision.getStrategyVersion());
        version.setReleaseId(decision.getReleaseId());
        version.setVariableSetVersion(decision.getVariableSetVersion());
        version.setOfflineDataVersion(decision.getOfflineDataVersion());
        version.setEngineVersion(decision.getEngineVersion());
        version.setRuleArtifactVersion(decision.getRuleArtifactHash());
        return version;
    }
}
