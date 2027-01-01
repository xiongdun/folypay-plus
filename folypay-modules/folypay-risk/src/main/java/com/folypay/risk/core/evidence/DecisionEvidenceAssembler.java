package com.folypay.risk.core.evidence;

import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.vo.DecisionDegradeVo;
import com.folypay.risk.domain.vo.DecisionTimelineItemVo;
import com.folypay.risk.domain.vo.DecisionVersionEvidenceVo;
import com.folypay.risk.domain.vo.ModelVersionEvidenceVo;
import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
import com.folypay.risk.domain.vo.RiskDecisionFeatureVo;
import com.folypay.risk.domain.vo.RiskDecisionModelVo;
import com.folypay.risk.domain.vo.RiskDecisionNodeVo;
import com.folypay.risk.domain.vo.RiskDecisionPayloadVo;
import com.folypay.risk.domain.vo.RiskDecisionRuleHitVo;
import com.folypay.risk.domain.vo.RiskDecisionVo;
import com.folypay.risk.domain.vo.RiskReviewActionVo;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 将同一证据快照组装为详情、版本清单和保留原始时间的时间线。
 */
@Component
public class DecisionEvidenceAssembler {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    /** 组装在线或归档详情，不改变任何证据时间。 */
    public RiskDecisionDetailVo toDetail(DecisionEvidence evidence) {
        RiskDecision decision = evidence.decision();
        RiskDecisionDetailVo detail = new RiskDecisionDetailVo();
        detail.setDecision(MapstructUtils.convert(decision, RiskDecisionVo.class));
        detail.setPayloads(MapstructUtils.convert(evidence.payloads(), RiskDecisionPayloadVo.class));
        detail.setNodes(MapstructUtils.convert(evidence.nodes(), RiskDecisionNodeVo.class));
        detail.setFeatures(MapstructUtils.convert(evidence.features(), RiskDecisionFeatureVo.class));
        detail.setRuleHits(MapstructUtils.convert(evidence.ruleHits(), RiskDecisionRuleHitVo.class));
        detail.setModels(MapstructUtils.convert(evidence.models(), RiskDecisionModelVo.class));
        detail.setReviewActions(MapstructUtils.convert(evidence.reviewActions(), RiskReviewActionVo.class));
        detail.setDegrades(degrades(evidence));
        applyDisposition(detail, decision);
        detail.setVersions(versions(evidence));
        detail.setTimeline(timeline(evidence));
        detail.setArchived("ARCHIVED".equals(decision.getArchiveStatus()));
        return detail;
    }

    private void applyDisposition(RiskDecisionDetailVo detail, RiskDecision decision) {
        if (StringUtils.isBlank(decision.getDispositionJson())) {
            return;
        }
        StoredDisposition stored = jsonMapper.readValue(decision.getDispositionJson(), StoredDisposition.class);
        if (stored.dispositions() != null) {
            detail.setDispositions(stored.dispositions());
        }
        detail.setSuggestion(stored.suggestion());
    }

    private record StoredDisposition(List<RemoteRiskDisposition> dispositions, RemoteRiskSuggestion suggestion,
                                     List<java.util.Map<String, Object>> stages) {
    }

    private DecisionVersionEvidenceVo versions(DecisionEvidence evidence) {
        RiskDecision decision = evidence.decision();
        List<ModelVersionEvidenceVo> models = evidence.models().stream()
            .map(model -> new ModelVersionEvidenceVo(model.getModelCode(), model.getModelVersion(),
                model.getModelVersionId(), model.getArtifactUri(), model.getArtifactHash(),
                model.getEngineVersion(), model.getCallSeq()))
            .toList();
        return new DecisionVersionEvidenceVo(decision.getStrategyId(), decision.getStrategyVersion(),
            decision.getReleaseId(), decision.getVariableSetId(), decision.getVariableSetVersion(),
            decision.getOfflineDataVersion(), decision.getEngineVersion(), decision.getRuleArtifactHash(), models);
    }

    private List<DecisionDegradeVo> degrades(DecisionEvidence evidence) {
        List<DecisionDegradeVo> result = new ArrayList<>();
        RiskDecision decision = evidence.decision();
        if (StringUtils.isNotBlank(decision.getDegradeCode())) {
            result.add(new DecisionDegradeVo(decision.getDegradeCode(), "DECISION", decision.getDegradeDetail(),
                decision.getDegradeDetail(), null, decision.getAttemptNo(), decision.getEndTime()));
        }
        evidence.nodes().stream().filter(node -> StringUtils.isNotBlank(node.getDegradeCode()))
            .forEach(node -> result.add(new DecisionDegradeVo(node.getDegradeCode(), node.getDegradeSource(),
                node.getDegradeReason(), node.getImpactScope(), node.getNodeId(), node.getAttemptNo(),
                node.getStartTime())));
        return List.copyOf(result);
    }

    private List<DecisionTimelineItemVo> timeline(DecisionEvidence evidence) {
        List<DecisionTimelineItemVo> result = new ArrayList<>();
        RiskDecision decision = evidence.decision();
        add(result, "DECISION_REQUESTED", decision.getRequestTime(), decision.getAttemptNo(),
            decision.getRequestId(), decision.getEngineVersion(), "请求接收");
        add(result, "DECISION_STARTED", decision.getStartTime(), decision.getAttemptNo(),
            decision.getRequestId(), decision.getEngineVersion(), "执行开始");
        add(result, "DECISION_FINISHED", decision.getEndTime(), decision.getAttemptNo(),
            decision.getRequestId(), decision.getStrategyVersion(), decision.getRiskResult());
        evidence.nodes().forEach(node -> add(result, "NODE", node.getStartTime(), node.getAttemptNo(),
            String.valueOf(node.getNodeRecordId()), node.getStrategyVersion(), node.getNodeId()));
        evidence.ruleHits().forEach(rule -> add(result, "RULE_HIT", rule.getHitTime(), rule.getAttemptNo(),
            String.valueOf(rule.getRuleHitId()), rule.getRuleVersion(), rule.getRuleCode()));
        evidence.models().forEach(model -> add(result, "MODEL", model.getStartTime(), model.getAttemptNo(),
            String.valueOf(model.getDecisionModelId()), model.getModelVersion(), model.getModelCode()));
        evidence.reviewActions().forEach(action -> add(result, "REVIEW_ACTION", action.getActionTime(), null,
            String.valueOf(action.getActionId()), null, action.getActionType()));
        result.sort(Comparator.comparing(DecisionTimelineItemVo::occurredAt,
                Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(DecisionTimelineItemVo::eventType)
            .thenComparing(DecisionTimelineItemVo::referenceId));
        return List.copyOf(result);
    }

    private void add(List<DecisionTimelineItemVo> timeline, String eventType, LocalDateTime occurredAt,
                     Integer attemptNo, String referenceId, String version, String summary) {
        if (occurredAt != null) {
            timeline.add(new DecisionTimelineItemVo(eventType, occurredAt, attemptNo, referenceId, version, summary));
        }
    }
}
