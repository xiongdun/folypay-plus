package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.evidence.DecisionArchiveRepository;
import com.folypay.risk.core.evidence.DecisionEvidence;
import com.folypay.risk.core.evidence.DecisionEvidenceAssembler;
import com.folypay.risk.core.evidence.DecisionEvidenceRepository;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 多模型、多降级及原始时间的纯离线聚合查询测试。
 */
@DisplayName("决策证据聚合查询")
class DecisionEvidenceQueryServiceTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 1, 15, 10, 0);

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("详情保留两个模型、两个降级、版本、人工动作和每类原始时间")
    void shouldAggregateMultipleModelsAndDegradesWithOriginalTimes() {
        DecisionEvidenceRepository online = mock(DecisionEvidenceRepository.class);
        DecisionArchiveRepository archive = mock(DecisionArchiveRepository.class);
        DecisionEvidence evidence = sampleEvidence();
        when(online.findOnline(1001L)).thenReturn(evidence);
        DecisionEvidenceQueryService service = new DecisionEvidenceQueryService(online, archive,
            new DecisionEvidenceAssembler());

        RiskDecisionDetailVo detail = service.getOnlineDetail(1001L);

        assertAll(
            () -> assertFalse(detail.isArchived()),
            () -> assertEquals(2, detail.getModels().size()),
            () -> assertEquals(2, detail.getDegrades().size()),
            () -> assertEquals(List.of("MODEL-V1", "MODEL-V2"),
                detail.getVersions().models().stream().map(model -> model.modelVersion()).toList()),
            () -> assertEquals("STRATEGY-V7", detail.getVersions().strategyVersion()),
            () -> assertEquals(1, detail.getReviewActions().size()),
            () -> assertEquals("MANUAL", detail.getReviewActions().getFirst().getBeforeResult()),
            () -> assertEquals(2, detail.getFeatures().size()),
            () -> assertEquals(1, detail.getRuleHits().size()),
            () -> assertEquals(1, detail.getPayloads().size()),
            () -> assertEquals(BASE, detail.getTimeline().getFirst().occurredAt()),
            () -> assertTrue(detail.getTimeline().stream().anyMatch(item -> item.occurredAt().equals(BASE.plusMinutes(8))
                && "REVIEW_ACTION".equals(item.eventType()))),
            () -> assertTrue(detail.getTimeline().stream().anyMatch(item -> item.occurredAt().equals(BASE.plusMinutes(3))
                && "MODEL".equals(item.eventType()))),
            () -> assertEquals(List.of("DS_TIMEOUT", "LIST_UNAVAILABLE"), detail.getDegrades().stream()
                .map(degrade -> degrade.code()).toList()),
            () -> assertEquals("[\"buroScore\"]", detail.getDegrades().getFirst().impactScope())
        );
    }

    private DecisionEvidence sampleEvidence() {
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(1001L);
        decision.setSceneCode("CREDIT");
        decision.setRequestId("REQ-DETAIL");
        decision.setRequestTime(BASE);
        decision.setDecisionTime(BASE.plusSeconds(10));
        decision.setStartTime(BASE.plusMinutes(1));
        decision.setEndTime(BASE.plusMinutes(6));
        decision.setCreateTime(BASE.plusSeconds(1));
        decision.setArchiveStatus("ONLINE");
        decision.setAttemptNo(1);
        decision.setRiskResult("PASS");
        decision.setFinalFlag("Y");
        decision.setStrategyId(7L);
        decision.setStrategyVersion("STRATEGY-V7");
        decision.setReleaseId(70L);
        decision.setVariableSetId(8L);
        decision.setVariableSetVersion("VARIABLES-V3");
        decision.setOfflineDataVersion("OFFLINE-20260115");
        decision.setEngineVersion("ENGINE-1");
        decision.setRuleArtifactHash("a".repeat(64));

        RiskDecisionPayload payload = new RiskDecisionPayload();
        payload.setPayloadId(11L);
        payload.setDecisionId(1001L);
        payload.setAttemptNo(1);
        payload.setPayloadType("REQUEST");
        payload.setCreateTime(BASE);

        RiskDecisionNode firstNode = node(21L, 1, "FRAUD_NODE", "DS_TIMEOUT", BASE.plusMinutes(2));
        firstNode.setDegradeSource("BURO");
        firstNode.setDegradeReason("provider timeout");
        firstNode.setImpactScope("[\"buroScore\"]");
        RiskDecisionNode secondNode = node(22L, 2, "LIST_NODE", "LIST_UNAVAILABLE", BASE.plusMinutes(4));
        secondNode.setDegradeSource("DENY_LIST");
        secondNode.setDegradeReason("list unavailable");
        secondNode.setImpactScope("[\"listHit\"]");

        RiskDecisionFeature baseScore = feature(31L, "baseScore", new BigDecimal("620"), BASE.plusSeconds(20));
        RiskDecisionFeature fraudScore = feature(32L, "fraudScore", new BigDecimal("80"), BASE.plusSeconds(21));
        RiskDecisionRuleHit rule = new RiskDecisionRuleHit();
        rule.setRuleHitId(41L);
        rule.setDecisionId(1001L);
        rule.setAttemptNo(1);
        rule.setRuleCode("REVIEW_RULE");
        rule.setRuleVersion("STRATEGY-V7");
        rule.setHitTime(BASE.plusMinutes(5));

        RiskDecisionModel firstModel = model(51L, 1, "FRAUD", "MODEL-V1", "100", BASE.plusMinutes(3));
        RiskDecisionModel secondModel = model(52L, 2, "APPLICATION", "MODEL-V2", "620", BASE.plusMinutes(5));
        RiskReviewAction review = new RiskReviewAction();
        review.setActionId(61L);
        review.setDecisionId(1001L);
        review.setReviewTaskId(71L);
        review.setActionSeq(1);
        review.setActionType("OVERRIDE");
        review.setBeforeResult("MANUAL");
        review.setAfterResult("PASS");
        review.setOperatorId(9001L);
        review.setActionTime(BASE.plusMinutes(8));
        review.setCreateTime(BASE.plusMinutes(8));
        return new DecisionEvidence(decision, List.of(payload), List.of(firstNode, secondNode),
            List.of(baseScore, fraudScore), List.of(rule), List.of(firstModel, secondModel), List.of(review));
    }

    private RiskDecisionNode node(Long id, int sequence, String code, String degrade, LocalDateTime time) {
        RiskDecisionNode node = new RiskDecisionNode();
        node.setNodeRecordId(id);
        node.setDecisionId(1001L);
        node.setAttemptNo(1);
        node.setNodeSeq(sequence);
        node.setNodeId(code);
        node.setNodeType("RULE_SET");
        node.setStrategyVersion("STRATEGY-V7");
        node.setDegradeCode(degrade);
        node.setStartTime(time);
        node.setEndTime(time.plusSeconds(5));
        return node;
    }

    private RiskDecisionFeature feature(Long id, String code, BigDecimal value, LocalDateTime eventTime) {
        RiskDecisionFeature feature = new RiskDecisionFeature();
        feature.setFeatureId(id);
        feature.setDecisionId(1001L);
        feature.setAttemptNo(1);
        feature.setVariableCode(code);
        feature.setVariableVersion("VARIABLE-V1");
        feature.setDataType("NUMBER");
        feature.setValueNumber(value);
        feature.setEventTime(eventTime);
        feature.setAvailableTime(eventTime.plusSeconds(1));
        feature.setCalculateTime(eventTime.plusSeconds(2));
        return feature;
    }

    private RiskDecisionModel model(Long id, int sequence, String code, String version,
                                    String score, LocalDateTime start) {
        RiskDecisionModel model = new RiskDecisionModel();
        model.setDecisionModelId(id);
        model.setDecisionId(1001L);
        model.setAttemptNo(1);
        model.setCallSeq(sequence);
        model.setModelCode(code);
        model.setModelVersion(version);
        model.setModelVersionId((long) sequence);
        model.setArtifactUri("memory://" + code + "/" + version);
        model.setArtifactHash(version.equals("MODEL-V1") ? "b".repeat(64) : "c".repeat(64));
        model.setEngineVersion("ENGINE-1");
        model.setScore(new BigDecimal(score));
        model.setRiskLevel("LOW");
        model.setStartTime(start);
        model.setEndTime(start.plusSeconds(2));
        return model;
    }
}
