package com.folypay.risk.core.evidence;

import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskReviewAction;

import java.util.List;

/**
 * 在线或归档存储中的完整决策证据快照。
 */
public record DecisionEvidence(
    RiskDecision decision,
    List<RiskDecisionPayload> payloads,
    List<RiskDecisionNode> nodes,
    List<RiskDecisionFeature> features,
    List<RiskDecisionRuleHit> ruleHits,
    List<RiskDecisionModel> models,
    List<RiskReviewAction> reviewActions
) {
    public DecisionEvidence {
        payloads = payloads == null ? List.of() : List.copyOf(payloads);
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        features = features == null ? List.of() : List.copyOf(features);
        ruleHits = ruleHits == null ? List.of() : List.copyOf(ruleHits);
        models = models == null ? List.of() : List.copyOf(models);
        reviewActions = reviewActions == null ? List.of() : List.copyOf(reviewActions);
    }
}
