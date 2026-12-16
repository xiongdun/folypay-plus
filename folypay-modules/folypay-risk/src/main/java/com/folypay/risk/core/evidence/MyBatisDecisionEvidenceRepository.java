package com.folypay.risk.core.evidence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskDecisionNodeMapper;
import com.folypay.risk.mapper.RiskDecisionPayloadMapper;
import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 使用现有 MyBatis Mapper 聚合在线证据，不归并多模型或多降级记录。
 */
@Repository
@RequiredArgsConstructor
public class MyBatisDecisionEvidenceRepository implements DecisionEvidenceRepository {

    private final RiskDecisionMapper decisionMapper;
    private final RiskDecisionPayloadMapper payloadMapper;
    private final RiskDecisionNodeMapper nodeMapper;
    private final RiskDecisionFeatureMapper featureMapper;
    private final RiskDecisionRuleHitMapper ruleHitMapper;
    private final RiskDecisionModelMapper modelMapper;
    private final RiskReviewActionMapper reviewActionMapper;

    @Override
    public DecisionEvidence findOnline(Long decisionId) {
        RiskDecision decision = decisionMapper.selectById(decisionId);
        if (decision == null || "ARCHIVED".equals(decision.getArchiveStatus())) {
            return null;
        }
        List<RiskDecisionPayload> payloads = payloadMapper.selectList(Wrappers.lambdaQuery(RiskDecisionPayload.class)
            .eq(RiskDecisionPayload::getDecisionId, decisionId)
            .orderByAsc(RiskDecisionPayload::getAttemptNo, RiskDecisionPayload::getPayloadId));
        List<RiskDecisionNode> nodes = nodeMapper.selectList(Wrappers.lambdaQuery(RiskDecisionNode.class)
            .eq(RiskDecisionNode::getDecisionId, decisionId)
            .orderByAsc(RiskDecisionNode::getAttemptNo, RiskDecisionNode::getNodeSeq));
        List<RiskDecisionFeature> features = featureMapper.selectList(Wrappers.lambdaQuery(RiskDecisionFeature.class)
            .eq(RiskDecisionFeature::getDecisionId, decisionId)
            .orderByAsc(RiskDecisionFeature::getAttemptNo, RiskDecisionFeature::getVariableCode));
        List<RiskDecisionRuleHit> ruleHits = ruleHitMapper.selectList(Wrappers.lambdaQuery(RiskDecisionRuleHit.class)
            .eq(RiskDecisionRuleHit::getDecisionId, decisionId)
            .orderByAsc(RiskDecisionRuleHit::getAttemptNo, RiskDecisionRuleHit::getRuleHitId));
        List<RiskDecisionModel> models = modelMapper.selectList(Wrappers.lambdaQuery(RiskDecisionModel.class)
            .eq(RiskDecisionModel::getDecisionId, decisionId)
            .orderByAsc(RiskDecisionModel::getAttemptNo, RiskDecisionModel::getCallSeq));
        List<RiskReviewAction> reviewActions = reviewActionMapper.selectList(Wrappers.lambdaQuery(RiskReviewAction.class)
            .eq(RiskReviewAction::getDecisionId, decisionId)
            .orderByAsc(RiskReviewAction::getActionTime, RiskReviewAction::getActionId));
        return new DecisionEvidence(decision, payloads, nodes, features, ruleHits, models, reviewActions);
    }

    @Override
    public List<RiskDecision> findArchiveCandidates(LocalDateTime now, LocalDateTime onlineCutoff, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 1000));
        return decisionMapper.selectList(Wrappers.lambdaQuery(RiskDecision.class)
            .eq(RiskDecision::getArchiveStatus, "ONLINE")
            .eq(RiskDecision::getFinalFlag, FinalFlag.Y.getCode())
            .lt(RiskDecision::getDecisionTime, onlineCutoff)
            .and(retention -> retention.isNull(RiskDecision::getRetentionUntil)
                .or().lt(RiskDecision::getRetentionUntil, now))
            .orderByAsc(RiskDecision::getDecisionTime, RiskDecision::getDecisionId)
            .last("LIMIT " + safeLimit));
    }

    @Override
    public boolean markArchived(Long decisionId, LocalDateTime archiveTime, String archiveUri,
                                LocalDateTime retentionUntil) {
        return decisionMapper.update(null, Wrappers.lambdaUpdate(RiskDecision.class)
            .eq(RiskDecision::getDecisionId, decisionId)
            .eq(RiskDecision::getArchiveStatus, "ONLINE")
            .eq(RiskDecision::getFinalFlag, FinalFlag.Y.getCode())
            .set(RiskDecision::getArchiveStatus, "ARCHIVED")
            .set(RiskDecision::getArchiveTime, archiveTime)
            .set(RiskDecision::getArchiveUri, archiveUri)
            .set(RiskDecision::getRetentionUntil, retentionUntil)) > 0;
    }
}
