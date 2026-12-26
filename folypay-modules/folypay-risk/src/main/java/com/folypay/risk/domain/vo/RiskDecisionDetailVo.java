package com.folypay.risk.domain.vo;

import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import lombok.Data;

import java.util.List;

/**
 * 在线或归档决策的完整解释查询结果。
 */
@Data
public class RiskDecisionDetailVo {

    private RiskDecisionVo decision;
    private List<RiskDecisionPayloadVo> payloads = List.of();
    private List<RiskDecisionNodeVo> nodes = List.of();
    private List<RiskDecisionFeatureVo> features = List.of();
    private List<RiskDecisionRuleHitVo> ruleHits = List.of();
    private List<RiskDecisionModelVo> models = List.of();
    private List<RiskReviewActionVo> reviewActions = List.of();
    private List<DecisionDegradeVo> degrades = List.of();
    private List<RemoteRiskDisposition> dispositions = List.of();
    private RemoteRiskSuggestion suggestion;
    private DecisionVersionEvidenceVo versions;
    private List<DecisionTimelineItemVo> timeline = List.of();
    private boolean archived;
}
