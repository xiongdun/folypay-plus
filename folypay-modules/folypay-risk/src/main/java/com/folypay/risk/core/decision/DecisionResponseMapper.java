package com.folypay.risk.core.decision;

import com.folypay.risk.api.domain.RemoteRiskDecisionVersion;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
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
        response.setReasonCodes(parseReasonCodes(decision.getReasonCodes()));
        response.setDegradeCode(decision.getDegradeCode());
        response.setTotalCostMs(decision.getCostTime());
        response.getExtensions().put("sceneCode", decision.getSceneCode());
        response.getExtensions().put("attemptNo", decision.getAttemptNo());
        response.getExtensions().put("errorCode", decision.getErrorCode());
        response.setVersions(toRemoteVersion(decision));
        return response;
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
