package com.folypay.risk.service;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.config.properties.RiskEvidenceProperties;
import com.folypay.risk.controller.RiskDecisionController;
import com.folypay.risk.core.evidence.DecisionArchiveCodec;
import com.folypay.risk.core.evidence.DecisionArchiveRepository;
import com.folypay.risk.core.evidence.DecisionEvidence;
import com.folypay.risk.core.evidence.DecisionEvidenceAssembler;
import com.folypay.risk.core.evidence.DecisionEvidenceRepository;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionArchive;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 可配置留存、完整归档、归档查询与权限的纯内存离线测试。
 */
@DisplayName("决策留存与归档")
class DecisionArchiveServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 3, 1, 0, 0);

    private RiskEvidenceProperties properties;
    private DecisionArchiveCodec codec;
    private InMemoryEvidenceRepository evidenceRepository;
    private InMemoryArchiveRepository archiveRepository;
    private DecisionArchiveService archiveService;

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @BeforeEach
    void setUp() {
        properties = new RiskEvidenceProperties();
        properties.setEncryptionKey("0123456789abcdef");
        properties.setOnlineDays(30);
        properties.setRetentionDays(3650);
        properties.setArchiveBatchSize(10);
        codec = new DecisionArchiveCodec(JsonMapper.builder().build(), properties);
        evidenceRepository = new InMemoryEvidenceRepository();
        archiveRepository = new InMemoryArchiveRepository(codec);
        archiveService = new DecisionArchiveService(evidenceRepository, archiveRepository, codec, properties);
    }

    @Test
    @DisplayName("到期证据完整加密归档，归档查询保留全部明细和原始时间")
    void shouldArchiveCompleteEvidenceAndQueryWithSameStructure() throws Exception {
        DecisionEvidence evidence = evidence(1001L, NOW.minusDays(45));
        evidenceRepository.online.put(1001L, evidence);

        int archived = archiveService.archiveExpired(NOW);
        RiskDecisionArchive record = archiveRepository.records.get(1001L);
        DecisionEvidenceQueryService queryService = new DecisionEvidenceQueryService(evidenceRepository,
            archiveRepository, new DecisionEvidenceAssembler());
        RiskDecisionDetailVo detail = queryService.getArchivedDetail(1001L);

        assertAll(
            () -> assertEquals(1, archived),
            () -> assertNull(evidenceRepository.findOnline(1001L)),
            () -> assertEquals("ARCHIVED", evidence.decision().getArchiveStatus()),
            () -> assertEquals("2026-01", record.getArchiveMonth()),
            () -> assertEquals(evidence.decision().getDecisionTime(), record.getOriginalDecisionTime()),
            () -> assertEquals("Y", record.getEncryptionFlag()),
            () -> assertEquals(64, record.getPayloadHash().length()),
            () -> assertFalse(record.getArchivePayload().contains("REQ-ARCHIVE")),
            () -> assertTrue(detail.isArchived()),
            () -> assertEquals(1, detail.getPayloads().size()),
            () -> assertEquals(1, detail.getNodes().size()),
            () -> assertEquals(1, detail.getFeatures().size()),
            () -> assertEquals(1, detail.getRuleHits().size()),
            () -> assertEquals(1, detail.getModels().size()),
            () -> assertEquals(1, detail.getReviewActions().size()),
            () -> assertEquals(evidence.nodes().getFirst().getStartTime(), detail.getNodes().getFirst().getStartTime()),
            () -> assertEquals(evidence.reviewActions().getFirst().getActionTime(),
                detail.getReviewActions().getFirst().getActionTime()),
            () -> assertNotNull(DecisionArchiveService.class.getMethod("archiveExpired", LocalDateTime.class)
                .getAnnotation(Transactional.class))
        );
    }

    @Test
    @DisplayName("在线留存期内的最终决策不被归档")
    void shouldRetainRecentDecisionOnline() {
        evidenceRepository.online.put(1002L, evidence(1002L, NOW.minusDays(5)));

        int archived = archiveService.archiveExpired(NOW);

        assertAll(
            () -> assertEquals(0, archived),
            () -> assertTrue(archiveRepository.records.isEmpty()),
            () -> assertNotNull(evidenceRepository.findOnline(1002L))
        );
    }

    @Test
    @DisplayName("在线与归档详情使用同一查询权限，回放使用独立权限")
    void shouldKeepPermissionsOnArchivedControllerMethods() throws Exception {
        Method online = RiskDecisionController.class.getMethod("getInfo", Long.class);
        Method archived = RiskDecisionController.class.getMethod("getArchiveInfo", Long.class);
        Method replay = RiskDecisionController.class.getMethod("replay", Long.class);

        assertAll(
            () -> assertEquals("risk:decision:query", online.getAnnotation(SaCheckPermission.class).value()[0]),
            () -> assertEquals(online.getAnnotation(SaCheckPermission.class).value()[0],
                archived.getAnnotation(SaCheckPermission.class).value()[0]),
            () -> assertEquals("risk:decision:replay", replay.getAnnotation(SaCheckPermission.class).value()[0])
        );
    }

    private DecisionEvidence evidence(Long id, LocalDateTime decisionTime) {
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(id);
        decision.setSceneCode("CREDIT");
        decision.setRequestId("REQ-ARCHIVE-" + id);
        decision.setDecisionTime(decisionTime);
        decision.setRequestTime(decisionTime.minusSeconds(2));
        decision.setStartTime(decisionTime.plusSeconds(1));
        decision.setEndTime(decisionTime.plusSeconds(8));
        decision.setCreateTime(decisionTime);
        decision.setProcessStatus("SUCCESS");
        decision.setRiskResult("PASS");
        decision.setFinalFlag("Y");
        decision.setRiskScore(new BigDecimal("780.0000"));
        decision.setRiskLevel("LOW");
        decision.setAttemptNo(1);
        decision.setArchiveStatus("ONLINE");
        decision.setSensitiveLevel("SENSITIVE");
        decision.setStrategyVersion("STRATEGY-V1");
        decision.setEngineVersion("ENGINE-1");

        RiskDecisionPayload payload = new RiskDecisionPayload();
        payload.setPayloadId(id * 10 + 1);
        payload.setDecisionId(id);
        payload.setAttemptNo(1);
        payload.setPayloadType("REQUEST");
        payload.setPayloadSummary("{\"requestId\":\"REQ-ARCHIVE-" + id + "\"}");
        payload.setPayloadHash("a".repeat(64));
        payload.setCreateTime(decisionTime);
        RiskDecisionNode node = new RiskDecisionNode();
        node.setNodeRecordId(id * 10 + 2);
        node.setDecisionId(id);
        node.setAttemptNo(1);
        node.setNodeSeq(1);
        node.setNodeId("POLICY");
        node.setNodeType("RULE_SET");
        node.setStartTime(decisionTime.plusSeconds(2));
        node.setEndTime(decisionTime.plusSeconds(3));
        node.setDegradeCode("DS_TIMEOUT");
        node.setDegradeSource("BURO");
        RiskDecisionFeature feature = new RiskDecisionFeature();
        feature.setFeatureId(id * 10 + 3);
        feature.setDecisionId(id);
        feature.setAttemptNo(1);
        feature.setVariableCode("baseScore");
        feature.setDataType("NUMBER");
        feature.setValueNumber(new BigDecimal("800"));
        feature.setEventTime(decisionTime);
        feature.setAvailableTime(decisionTime.plusSeconds(1));
        RiskDecisionRuleHit rule = new RiskDecisionRuleHit();
        rule.setRuleHitId(id * 10 + 4);
        rule.setDecisionId(id);
        rule.setAttemptNo(1);
        rule.setRuleCode("PASS_RULE");
        rule.setRuleVersion("STRATEGY-V1");
        rule.setHitTime(decisionTime.plusSeconds(4));
        RiskDecisionModel model = new RiskDecisionModel();
        model.setDecisionModelId(id * 10 + 5);
        model.setDecisionId(id);
        model.setAttemptNo(1);
        model.setCallSeq(1);
        model.setModelCode("FRAUD");
        model.setModelVersion("MODEL-V1");
        model.setArtifactHash("b".repeat(64));
        model.setArtifactUri("memory://model-v1");
        model.setScore(new BigDecimal("110.00"));
        model.setStartTime(decisionTime.plusSeconds(5));
        model.setEndTime(decisionTime.plusSeconds(6));
        RiskReviewAction review = new RiskReviewAction();
        review.setActionId(id * 10 + 6);
        review.setDecisionId(id);
        review.setReviewTaskId(id + 5000);
        review.setActionSeq(1);
        review.setBeforeResult("MANUAL");
        review.setAfterResult("PASS");
        review.setActionTime(decisionTime.plusSeconds(7));
        review.setCreateTime(decisionTime.plusSeconds(7));
        return new DecisionEvidence(decision, List.of(payload), List.of(node), List.of(feature), List.of(rule),
            List.of(model), List.of(review));
    }

    private static final class InMemoryEvidenceRepository implements DecisionEvidenceRepository {
        private final Map<Long, DecisionEvidence> online = new LinkedHashMap<>();

        @Override
        public DecisionEvidence findOnline(Long decisionId) {
            DecisionEvidence evidence = online.get(decisionId);
            return evidence != null && !"ARCHIVED".equals(evidence.decision().getArchiveStatus()) ? evidence : null;
        }

        @Override
        public List<RiskDecision> findArchiveCandidates(LocalDateTime now, LocalDateTime onlineCutoff, int limit) {
            List<RiskDecision> result = new ArrayList<>();
            for (DecisionEvidence evidence : online.values()) {
                RiskDecision decision = evidence.decision();
                if ("ONLINE".equals(decision.getArchiveStatus()) && "Y".equals(decision.getFinalFlag())
                    && decision.getDecisionTime().isBefore(onlineCutoff)
                    && (decision.getRetentionUntil() == null || decision.getRetentionUntil().isBefore(now))) {
                    result.add(decision);
                    if (result.size() == limit) {
                        break;
                    }
                }
            }
            return result;
        }

        @Override
        public boolean markArchived(Long decisionId, LocalDateTime archiveTime, String archiveUri,
                                    LocalDateTime retentionUntil) {
            DecisionEvidence evidence = online.get(decisionId);
            if (evidence == null) {
                return false;
            }
            evidence.decision().setArchiveStatus("ARCHIVED");
            evidence.decision().setArchiveTime(archiveTime);
            evidence.decision().setArchiveUri(archiveUri);
            evidence.decision().setRetentionUntil(retentionUntil);
            return true;
        }
    }

    private static final class InMemoryArchiveRepository implements DecisionArchiveRepository {
        private final Map<Long, RiskDecisionArchive> records = new LinkedHashMap<>();
        private final DecisionArchiveCodec codec;

        private InMemoryArchiveRepository(DecisionArchiveCodec codec) {
            this.codec = codec;
        }

        @Override
        public void save(RiskDecisionArchive archive) {
            if (records.putIfAbsent(archive.getDecisionId(), archive) != null) {
                throw new IllegalStateException("duplicate decision archive");
            }
        }

        @Override
        public DecisionEvidence findEvidence(Long decisionId) {
            RiskDecisionArchive archive = records.get(decisionId);
            return archive == null ? null : codec.decode(archive);
        }

        @Override
        public RiskDecisionArchive findRecord(Long decisionId) {
            return records.get(decisionId);
        }
    }
}
