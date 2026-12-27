package com.folypay.credit.core;

import com.folypay.risk.api.domain.RemoteRiskDecisionVo;

/**
 * 将 risk 远程决策契约转换为 credit 内部风险结果模型。
 */
public final class RiskResponseMapper {

    private RiskResponseMapper() {
    }

    /**
     * 映射远程决策状态与结果，保留异步处理状态、处置建议与补充字段。
     *
     * @param response risk 返回的决策契约
     * @return credit 内部结果
     */
    public static RiskResult toRiskResult(RemoteRiskDecisionVo response) {
        if (response == null) {
            return null;
        }
        RiskResult result = new RiskResult();
        result.setDecisionId(response.getDecisionId());
        result.setRequestId(response.getRequestId());
        result.setProcessStatus(response.getProcessStatus());
        result.setRiskResult(response.getRiskResult());
        result.setFinalFlag(Boolean.TRUE.equals(response.getFinalFlag()));
        result.setScore(response.getRiskScore());
        result.setFraudScore(response.getFraudScore());
        result.setGrade(response.getRiskGrade());
        result.setReasons(response.getReasonCodes());
        result.setSuggestAmount(response.getSuggestAmount());
        result.setRate(response.getSuggestRate());
        result.setVersions(response.getVersions());
        result.setDegrade(response.getDegradeCode());
        result.setCost(response.getTotalCostMs());
        result.setSupplementItems(response.getSupplementItems());
        result.setSupplementDeadline(response.getSupplementDeadline());
        result.setDueTime(response.getDueTime());
        result.setReviewStatus(response.getReviewStatus());
        result.setDispositions(response.getDispositions() == null ? new java.util.ArrayList<>()
            : new java.util.ArrayList<>(response.getDispositions()));
        result.setSuggestion(response.getSuggestion());
        result.setExtensions(response.getExtensions() == null ? new java.util.LinkedHashMap<>()
            : new java.util.LinkedHashMap<>(response.getExtensions()));
        return result;
    }
}
