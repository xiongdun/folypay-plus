//package com.folypay.risk.service;
//
//import com.folypay.common.core.exception.ServiceException;
//import com.folypay.common.encrypt.utils.EncryptUtils;
//import com.folypay.risk.core.evidence.HistoricalArtifactStore;
//import com.folypay.risk.core.evidence.HistoricalModelArtifact;
//import com.folypay.risk.core.evidence.HistoricalStrategyArtifact;
//import com.folypay.risk.core.evidence.TieredEvidencePayloadStorage;
//import com.folypay.risk.core.model.ScorecardModelExecutor;
//import com.folypay.risk.core.strategy.CompiledStrategy;
//import com.folypay.risk.core.strategy.StrategyCompiler;
//import com.folypay.risk.core.strategy.StrategyDefinition;
//import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
//import com.folypay.risk.core.strategy.StrategyNode;
//import com.folypay.risk.domain.RiskDecision;
//import com.folypay.risk.domain.RiskDecisionFeature;
//import com.folypay.risk.domain.RiskDecisionModel;
//import com.folypay.risk.domain.RiskDecisionNode;
//import com.folypay.risk.domain.vo.DecisionReplayReportVo;
//import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
//import com.folypay.risk.mapper.RiskDecisionMapper;
//import com.folypay.risk.mapper.RiskDecisionModelMapper;
//import com.folypay.risk.mapper.RiskDecisionNodeMapper;
//import com.folypay.risk.support.H2EntitySchema;
//import com.folypay.risk.support.OfflineCreditRiskTestConfig;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
//import tools.jackson.databind.json.JsonMapper;
//
//import javax.sql.DataSource;
//import java.math.BigDecimal;
//import java.time.LocalDateTime;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.TreeMap;
//
//import static org.junit.jupiter.api.Assertions.assertAll;
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertFalse;
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.junit.jupiter.api.Assertions.assertTrue;
//
///** 10.4 跨策略/模型版本、制品篡改和归档证据的 H2 集成回放。 */
//@SpringJUnitConfig(OfflineCreditRiskTestConfig.class)
//@DisplayName("历史制品与归档证据集成回放")
//class DecisionReplayEvidenceAcceptanceTest {
//
//    @Autowired
//    private DataSource dataSource;
//    @Autowired
//    private JdbcTemplate jdbcTemplate;
//    @Autowired
//    private JsonMapper jsonMapper;
//    @Autowired
//    private RiskDecisionMapper decisionMapper;
//    @Autowired
//    private RiskDecisionNodeMapper nodeMapper;
//    @Autowired
//    private RiskDecisionFeatureMapper featureMapper;
//    @Autowired
//    private RiskDecisionModelMapper modelMapper;
//    @Autowired
//    private DecisionEvidenceQueryService evidenceQueryService;
//    @Autowired
//    private TieredEvidencePayloadStorage payloadStorage;
//    @Autowired
//    private DecisionArchiveService archiveService;
//
//    private final InMemoryArtifactStore artifactStore = new InMemoryArtifactStore();
//    private DecisionReplayService replayService;
//
//    @BeforeEach
//    void setUp() throws Exception {
//        H2EntitySchema.reset(dataSource);
//        artifactStore.strategies.clear();
//        artifactStore.models.clear();
//        replayService = new DecisionReplayService(evidenceQueryService, artifactStore, payloadStorage,
//            new StrategyDefinitionCodec(jsonMapper), jsonMapper, List.of(new ScorecardModelExecutor(jsonMapper)));
//    }
//
//    @Test
//    @DisplayName("V1/V2 原制品确定性一致，篡改拒绝且归档后仍使用历史版本回放")
//    void shouldReplayAcrossVersionsAndRejectTamperedArtifactAfterArchive() {
//        persistEvidence("V1");
//        persistEvidence("V2");
//        registerArtifacts("V1");
//        registerArtifacts("V2");
//
//        DecisionReplayReportVo v1 = replayService.replay(1001L);
//        DecisionReplayReportVo v2 = replayService.replay(1002L);
//        assertConsistent(v1, "V1", "110.00");
//        assertConsistent(v2, "V2", "220.00");
//
//        artifactStore.models.put("MODEL-V1", modelArtifact(modelContent("V2")));
//        DecisionReplayReportVo tampered = replayService.replay(1001L);
//        assertAll(
//            () -> assertFalse(tampered.consistent()),
//            () -> assertEquals("DIFFERENT", tampered.status()),
//            () -> assertTrue(tampered.models().getFirst().differences().stream()
//                .anyMatch(item -> item.contains("MODEL_EXECUTION_ERROR") && item.contains("哈希不匹配"))),
//            () -> assertEquals("MODEL-V1", tampered.models().getFirst().modelVersion()),
//            () -> assertThrows(ServiceException.class, () -> replayService.replay(9999L))
//        );
//
//        artifactStore.models.put("MODEL-V1", modelArtifact(modelContent("V1")));
//        jdbcTemplate.update("UPDATE risk_decision SET decision_time = ? WHERE decision_id = 1001",
//            LocalDateTime.now().minusDays(45));
//        assertEquals(1, archiveService.archiveExpired(LocalDateTime.now()));
//        DecisionReplayReportVo archived = replayService.replay(1001L);
//        assertConsistent(archived, "V1", "110.00");
//        assertTrue(evidenceQueryService.getArchivedDetail(1001L).isArchived());
//    }
//
//    private void assertConsistent(DecisionReplayReportVo report, String version, String modelScore) {
//        assertAll(
//            () -> assertEquals("CONSISTENT", report.status()),
//            () -> assertTrue(report.consistent()),
//            () -> assertEquals("PASS", report.originalMachineResult()),
//            () -> assertEquals("PASS", report.replayedResult()),
//            () -> assertEquals("STRATEGY-" + version, report.strategyVersion()),
//            () -> assertEquals(List.of("POLICY"), report.replayedNodeIds()),
//            () -> assertEquals("MODEL-" + version, report.models().getFirst().modelVersion()),
//            () -> assertEquals(0, new BigDecimal(modelScore).compareTo(report.models().getFirst().replayedScore())),
//            () -> assertTrue(report.differences().isEmpty())
//        );
//    }
//
//    private void persistEvidence(String version) {
//        long decisionId = "V1".equals(version) ? 1001L : 1002L;
//        String strategyContent = strategyContent(version);
//        CompiledStrategy compiled = new StrategyCompiler().compile(new StrategyDefinitionCodec(jsonMapper)
//            .parse(strategyContent));
//        String modelContent = modelContent(version);
//        String modelInput = "{\"baseScore\":800}";
//        Map<String, Object> storedSnapshot = new TreeMap<>();
//        storedSnapshot.put("baseScore", new BigDecimal("800.0000000000"));
//        storedSnapshot.put("fraudScore", new BigDecimal("100.0000000000"));
//
//        RiskDecision decision = new RiskDecision();
//        decision.setDecisionId(decisionId);
//        decision.setSceneCode("CREDIT");
//        decision.setRequestId("REQ-H2-REPLAY-" + version);
//        decision.setCustomerId(2001L);
//        decision.setRequestTime(LocalDateTime.now().minusSeconds(2));
//        decision.setDecisionTime(LocalDateTime.now());
//        decision.setProcessStatus("SUCCESS");
//        decision.setRiskResult("PASS");
//        decision.setFinalFlag("Y");
//        decision.setRiskScore(new BigDecimal("780.0000"));
//        decision.setRiskLevel("LOW");
//        decision.setAttemptNo(1);
//        decision.setArchiveStatus("ONLINE");
//        decision.setSensitiveLevel("INTERNAL");
//        decision.setStrategyId(1L);
//        decision.setStrategyVersion("STRATEGY-" + version);
//        decision.setVariableSetVersion("VARIABLES-V1");
//        decision.setEngineVersion("ENGINE-1");
//        decision.setRuleArtifactHash(compiled.artifactHash());
//        decision.setRequestHash(EncryptUtils.encryptBySha256(decision.getRequestId()));
//        decision.setSnapshotUri("");
//        decision.setSnapshotHash(EncryptUtils.encryptBySha256(jsonMapper.writeValueAsString(storedSnapshot)));
//        decisionMapper.insert(decision);
//
//        RiskDecisionNode node = new RiskDecisionNode();
//        node.setDecisionId(decisionId);
//        node.setAttemptNo(1);
//        node.setNodeSeq(1);
//        node.setNodeId("POLICY");
//        node.setNodeType("RULE_SET");
//        node.setNodeStatus("SUCCESS");
//        nodeMapper.insert(node);
//        featureMapper.insert(feature(decisionId, "baseScore", "800"));
//        featureMapper.insert(feature(decisionId, "fraudScore", "100"));
//
//        RiskDecisionModel model = new RiskDecisionModel();
//        model.setDecisionId(decisionId);
//        model.setAttemptNo(1);
//        model.setCallSeq(1);
//        model.setModelId(11L);
//        model.setModelVersionId("V1".equals(version) ? 21L : 22L);
//        model.setModelCode("FRAUD");
//        model.setModelVersion("MODEL-" + version);
//        model.setArtifactUri("memory://models/FRAUD/" + version);
//        model.setArtifactHash(EncryptUtils.encryptBySha256(modelContent));
//        model.setEngineVersion("ENGINE-1");
//        model.setInputSummary(modelInput);
//        model.setInputUri("");
//        model.setInputHash(EncryptUtils.encryptBySha256(modelInput));
//        model.setScore(new BigDecimal("V1".equals(version) ? "110.00" : "220.00"));
//        model.setRiskLevel("LOW");
//        model.setModelStatus("SUCCESS");
//        modelMapper.insert(model);
//    }
//
//    private RiskDecisionFeature feature(long decisionId, String code, String value) {
//        RiskDecisionFeature feature = new RiskDecisionFeature();
//        feature.setDecisionId(decisionId);
//        feature.setAttemptNo(1);
//        feature.setVariableCode(code);
//        feature.setVariableVersion("VARIABLE-1");
//        feature.setDataType("NUMBER");
//        feature.setValueNumber(new BigDecimal(value));
//        feature.setSourceType("CONTEXT");
//        return feature;
//    }
//
//    private void registerArtifacts(String version) {
//        artifactStore.strategies.put("STRATEGY-" + version,
//            new HistoricalStrategyArtifact(strategyContent(version), "ENGINE-1"));
//        artifactStore.models.put("MODEL-" + version, modelArtifact(modelContent(version)));
//    }
//
//    private String strategyContent(String version) {
//        StrategyDefinition definition = new StrategyDefinition("1", "STRATEGY-" + version, "POLICY",
//            List.of(StrategyNode.of("POLICY", "RULE_SET")), List.of());
//        return new StrategyDefinitionCodec(jsonMapper).toJson(definition);
//    }
//
//    private HistoricalModelArtifact modelArtifact(String content) {
//        return new HistoricalModelArtifact("SCORECARD", "1", "VARIABLES-V1", content, "ENGINE-1", true);
//    }
//
//    private String modelContent(String version) {
//        int base = "V1".equals(version) ? 100 : 200;
//        int bin = "V1".equals(version) ? 10 : 20;
//        return """
//            {"baseScore":%d,"scale":2,"roundingMode":"HALF_UP",
//             "variables":[{"code":"baseScore","weight":1,
//               "missing":{"action":"USE_SCORE","score":0,"reasonCode":"MISSING"},
//               "bins":[{"code":"ALL","lower":0,"upper":1000,"score":%d,"reasonCode":"SCORED"}]}],
//             "grades":[{"grade":"LOW","lower":0,"upper":1000}]}
//            """.formatted(base, bin);
//    }
//
//    private static final class InMemoryArtifactStore implements HistoricalArtifactStore {
//        private final Map<String, HistoricalStrategyArtifact> strategies = new HashMap<>();
//        private final Map<String, HistoricalModelArtifact> models = new HashMap<>();
//
//        @Override
//        public HistoricalStrategyArtifact loadStrategy(RiskDecision decision) {
//            HistoricalStrategyArtifact artifact = strategies.get(decision.getStrategyVersion());
//            if (artifact == null) {
//                throw new ServiceException("原策略制品不存在: " + decision.getStrategyVersion());
//            }
//            return artifact;
//        }
//
//        @Override
//        public HistoricalModelArtifact loadModel(RiskDecisionModel evidence) {
//            HistoricalModelArtifact artifact = models.get(evidence.getModelVersion());
//            if (artifact == null) {
//                throw new ServiceException("原模型制品不存在: " + evidence.getModelVersion());
//            }
//            return artifact;
//        }
//    }
//}
