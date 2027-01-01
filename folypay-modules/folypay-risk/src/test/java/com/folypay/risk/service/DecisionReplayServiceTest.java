package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.config.properties.RiskEvidenceProperties;
import com.folypay.risk.core.evidence.DecisionEvidence;
import com.folypay.risk.core.evidence.EvidenceObjectStorage;
import com.folypay.risk.core.evidence.HistoricalArtifactStore;
import com.folypay.risk.core.evidence.HistoricalModelArtifact;
import com.folypay.risk.core.evidence.HistoricalStrategyArtifact;
import com.folypay.risk.core.evidence.TieredEvidencePayloadStorage;
import com.folypay.risk.core.model.ScorecardModelExecutor;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.vo.DecisionReplayReportVo;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.core.strategy.StageAssessment;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 跨策略、跨模型版本回放测试；无数据库、OSS 或外部数据源连接。
 */
@DisplayName("历史制品确定性回放")
class DecisionReplayServiceTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyDefinitionCodec strategyCodec = new StrategyDefinitionCodec(jsonMapper);
    private final InMemoryArtifactStore artifactStore = new InMemoryArtifactStore();

    @BeforeAll
    static void initializeJson() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.getBeanFactory().registerSingleton("converter", new io.github.linpeilie.Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @ParameterizedTest
    @ValueSource(strings = {"V1", "V2"})
    @DisplayName("使用各自原快照、原策略和原模型制品跨版本得到一致报告")
    void shouldReplayAcrossStrategyAndModelVersions(String version) {
        DecisionEvidence evidence = evidence(version);
        CompiledStrategy original = new StrategyCompiler().compile(definition(version));
        CompiledStrategy roundTrip = new StrategyCompiler().compile(strategyCodec.parse(strategyContent(version)));
        assertEquals(original.artifactHash(), roundTrip.artifactHash(),
            () -> original.normalizedContent() + "\n---\n" + roundTrip.normalizedContent());
        artifactStore.register(evidence, strategyContent(version), modelArtifact(version, modelContent(version)));
        DecisionReplayService service = service(evidence);

        DecisionReplayReportVo report = service.replay(1000L + (version.charAt(1) - '0'));

        assertAll(
            () -> assertEquals("CONSISTENT", report.status(), () -> report.differences().toString()),
            () -> assertTrue(report.consistent()),
            () -> assertEquals("PASS", report.originalMachineResult()),
            () -> assertEquals("PASS", report.replayedResult()),
            () -> assertEquals(List.of("POLICY"), report.replayedNodeIds()),
            () -> assertEquals("STRATEGY-" + version, report.strategyVersion()),
            () -> assertEquals(1, report.models().size()),
            () -> assertEquals("MODEL-" + version, report.models().getFirst().modelVersion()),
            () -> assertEquals(0, new BigDecimal("V1".equals(version) ? "110.00" : "220.00")
                .compareTo(report.models().getFirst().replayedScore())),
            () -> assertTrue(report.differences().isEmpty())
        );
    }

    @Test
    @DisplayName("含阶段策略回放确定性重现阶段结论、跳过节点与授信阶段未执行证据")
    void shouldReplayStagedStrategyWithStageVerdictsAndSkippedNodes() {
        StrategyDefinition definition = stagedDefinition();
        CompiledStrategy compiled = new StrategyCompiler().compile(definition);
        long decisionId = 2001L;
        Map<String, Object> variables = new TreeMap<>();
        variables.put("fraudReject", BigDecimal.ONE);
        variables.put("creditReject", BigDecimal.ZERO);
        String snapshot = jsonMapper.writeValueAsString(variables);
        RemoteRiskDisposition rejectDisposition = new RemoteRiskDisposition();
        rejectDisposition.setCode("REJECT");
        rejectDisposition.setTarget("APPLICANT");
        rejectDisposition.setPriority(100);
        rejectDisposition.setReasonCode("FRAUD_REJECT");
        List<Map<String, Object>> blocked = List.of(
            Map.of("nodeId", "credit_rule", "stage", "CREDIT", "gateFromStage", "FRAUD",
                "actualVerdict", "REJECT", "allowedVerdicts", List.of("PASS")),
            Map.of("nodeId", "credit_verify", "stage", "CREDIT", "gateFromStage", "FRAUD",
                "actualVerdict", "REJECT", "allowedVerdicts", List.of("PASS")));
        List<Map<String, Object>> stages = List.of(
            new StageAssessment("FRAUD", "REJECT", List.of("FRAUD_REJECT"), null, null,
                List.of("fraud_rule"), List.of(), List.of()).toMap(),
            new StageAssessment("CREDIT", "SKIPPED", List.of("STAGE_GATE_BLOCKED"), null, null,
                List.of(), List.of("credit_rule", "credit_verify"), blocked).toMap());
        Map<String, Object> envelope = new java.util.LinkedHashMap<>();
        envelope.put("dispositions", List.of(rejectDisposition));
        envelope.put("suggestion", null);
        envelope.put("stages", stages);

        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(decisionId);
        decision.setSceneCode("CREDIT");
        decision.setRequestId("REQ-REPLAY-STAGED");
        decision.setAttemptNo(1);
        decision.setArchiveStatus("ONLINE");
        decision.setRiskResult("REJECT");
        decision.setFinalFlag("Y");
        decision.setReasonCodes(jsonMapper.writeValueAsString(List.of("FRAUD_REJECT")));
        decision.setDegradeCode("STAGE_GATE_BLOCKED");
        decision.setDispositionJson(jsonMapper.writeValueAsString(envelope));
        decision.setStrategyId(1L);
        decision.setStrategyVersion("STRATEGY-STAGED-V1");
        decision.setVariableSetVersion("VARIABLES-VS2");
        decision.setEngineVersion("ENGINE-1");
        decision.setRuleArtifactHash(compiled.artifactHash());
        decision.setSnapshotUri("");
        decision.setSnapshotHash(EncryptUtils.encryptBySha256(snapshot));

        RiskDecisionNode fraudNode = new RiskDecisionNode();
        fraudNode.setNodeRecordId(decisionId * 10);
        fraudNode.setDecisionId(decisionId);
        fraudNode.setAttemptNo(1);
        fraudNode.setNodeSeq(1);
        fraudNode.setNodeId("fraud_rule");
        fraudNode.setNodeType("RULE_SET");
        fraudNode.setNodeStatus("SUCCESS");
        RiskDecisionNode skippedRule = new RiskDecisionNode();
        skippedRule.setNodeRecordId(decisionId * 10 + 1);
        skippedRule.setDecisionId(decisionId);
        skippedRule.setAttemptNo(1);
        skippedRule.setNodeSeq(2);
        skippedRule.setNodeId("credit_rule");
        skippedRule.setNodeType("RULE_SET");
        skippedRule.setNodeStatus("SKIPPED");
        skippedRule.setDegradeCode("STAGE_GATE_BLOCKED");
        RiskDecisionNode skippedVerify = new RiskDecisionNode();
        skippedVerify.setNodeRecordId(decisionId * 10 + 2);
        skippedVerify.setDecisionId(decisionId);
        skippedVerify.setAttemptNo(1);
        skippedVerify.setNodeSeq(3);
        skippedVerify.setNodeId("credit_verify");
        skippedVerify.setNodeType("RULE_SET");
        skippedVerify.setNodeStatus("SKIPPED");
        skippedVerify.setDegradeCode("STAGE_GATE_BLOCKED");
        List<RiskDecisionFeature> features = variables.entrySet().stream().map(entry -> {
            RiskDecisionFeature feature = new RiskDecisionFeature();
            feature.setDecisionId(decisionId);
            feature.setAttemptNo(1);
            feature.setVariableCode(entry.getKey());
            feature.setDataType("NUMBER");
            feature.setValueNumber((BigDecimal) entry.getValue());
            return feature;
        }).toList();
        DecisionEvidence evidence = new DecisionEvidence(decision, List.of(),
            List.of(fraudNode, skippedRule, skippedVerify), features, List.of(), List.of(), List.of());
        artifactStore.strategies.put(decision.getStrategyVersion(),
            new HistoricalStrategyArtifact(strategyCodec.toJson(definition), "ENGINE-1"));
        DecisionReplayService service = service(evidence);

        DecisionReplayReportVo report = service.replay(decisionId);

        assertAll(
            () -> assertEquals("CONSISTENT", report.status(), () -> report.differences().toString()),
            () -> assertTrue(report.consistent()),
            () -> assertEquals("REJECT", report.replayedResult()),
            () -> assertEquals(List.of("fraud_rule"), report.replayedNodeIds()),
            () -> assertEquals(List.of("credit_rule", "credit_verify"), report.skippedNodeIds()),
            () -> assertEquals(2, report.replayedStages().size()),
            () -> assertEquals("REJECT", report.replayedStages().get(0).get("verdict")),
            () -> assertEquals("SKIPPED", report.replayedStages().get(1).get("verdict")),
            () -> assertEquals(List.of("credit_rule", "credit_verify"),
                report.replayedStages().get(1).get("skippedNodeIds"))
        );
    }

    private StrategyDefinition stagedDefinition() {
        Map<String, Object> fraudConfig = Map.of("rules", List.of(
            Map.of("ruleCode", "FRAUD_REJECT", "priority", 100, "stopOnHit", "Y", "action", "REJECT",
                "reasonCode", "FRAUD_REJECT", "condition",
                Map.of("kind", "COMPARISON", "variableCode", "fraudReject", "valueType", "DECIMAL",
                    "operator", "GE", "operands", List.of(BigDecimal.ONE))),
            Map.of("ruleCode", "FRAUD_PASS", "priority", 1, "defaultRow", true, "action", "PASS",
                "reasonCode", "FRAUD_PASS")));
        Map<String, Object> creditConfig = Map.of("rules", List.of(
            Map.of("ruleCode", "CREDIT_REJECT", "priority", 100, "action", "REJECT",
                "reasonCode", "CREDIT_REJECT", "condition",
                Map.of("kind", "COMPARISON", "variableCode", "creditReject", "valueType", "DECIMAL",
                    "operator", "GE", "operands", List.of(BigDecimal.ONE))),
            Map.of("ruleCode", "CREDIT_PASS", "priority", 1, "defaultRow", true, "action", "PASS",
                "reasonCode", "CREDIT_PASS")));
        return new StrategyDefinition("CREDIT_DEFAULT", "STRATEGY-STAGED-V1", "fraud_rule",
            List.of(StrategyNode.staged("fraud_rule", "RULE_SET", fraudConfig, "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", creditConfig, "CREDIT"),
                StrategyNode.staged("credit_verify", "RULE_SET",
                    Map.of("rules", List.of(Map.of("ruleCode", "CREDIT_VERIFY", "priority", 1,
                        "defaultRow", true, "action", "PASS", "reasonCode", "CREDIT_VERIFY"))), "CREDIT")),
            List.of(StrategyEdge.between("credit_rule", "credit_verify")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))));
    }

    @Test
    @DisplayName("原模型制品被替换时返回明确差异且不加载当前模型")
    void shouldReportTamperedHistoricalModelArtifact() {
        DecisionEvidence evidence = evidence("V1");
        HistoricalModelArtifact tampered = modelArtifact("V1", modelContent("V2"));
        artifactStore.strategies.put("STRATEGY-V1", new HistoricalStrategyArtifact(strategyContent("V1"), "ENGINE-1"));
        artifactStore.models.put("MODEL-V1", tampered);
        DecisionReplayService service = service(evidence);

        DecisionReplayReportVo report = service.replay(1001L);

        assertAll(
            () -> assertFalse(report.consistent()),
            () -> assertEquals("DIFFERENT", report.status()),
            () -> assertTrue(report.models().getFirst().differences().stream()
                .anyMatch(item -> item.contains("MODEL_EXECUTION_ERROR") && item.contains("哈希不匹配"))),
            () -> assertEquals("MODEL-V1", report.models().getFirst().modelVersion())
        );
    }

    @Test
    @DisplayName("模型退役后仍按原制品哈希和输入快照完成历史回放")
    void shouldReplayRetiredModelWithOriginalArtifact() {
        DecisionEvidence evidence = evidence("V1");
        artifactStore.register(evidence, strategyContent("V1"), modelArtifact("V1", modelContent("V1")));
        evidence.decision().setArchiveStatus("RETIRED_MODEL_REPLAY");
        DecisionReplayService service = service(evidence);

        DecisionReplayReportVo report = service.replay(1001L);

        assertAll(
            () -> assertEquals("CONSISTENT", report.status(), () -> report.differences().toString()),
            () -> assertTrue(report.consistent()),
            () -> assertEquals("MODEL-V1", report.models().getFirst().modelVersion()),
            () -> assertEquals(evidence.models().getFirst().getArtifactHash(), report.models().getFirst().artifactHash()),
            () -> assertTrue(report.differences().isEmpty())
        );
    }

    @Test
    @DisplayName("历史策略制品不存在时返回 REPLAY_FAILED 而不是当前策略结果")
    void shouldFailClearlyWhenHistoricalStrategyIsMissing() {
        DecisionEvidence evidence = evidence("V2");
        DecisionReplayService service = service(evidence);

        DecisionReplayReportVo report = service.replay(1002L);

        assertAll(
            () -> assertEquals("REPLAY_FAILED", report.status()),
            () -> assertFalse(report.consistent()),
            () -> assertTrue(report.differences().getFirst().contains("原策略制品不存在")),
            () -> assertEquals("STRATEGY-V2", report.strategyVersion())
        );
    }

    private DecisionReplayService service(DecisionEvidence evidence) {
        DecisionEvidenceQueryService queryService = mock(DecisionEvidenceQueryService.class);
        when(queryService.getReplayEvidence(evidence.decision().getDecisionId())).thenReturn(evidence);
        RiskEvidenceProperties properties = new RiskEvidenceProperties();
        properties.setEncryptionKey("0123456789abcdef");
        EvidenceObjectStorage noObjectStorage = new EvidenceObjectStorage() {
            @Override
            public String put(String objectKey, byte[] content) {
                throw new AssertionError("回放不得写入对象存储");
            }

            @Override
            public byte[] get(String uri) {
                throw new AssertionError("DB 快照回放不应访问对象存储");
            }
        };
        TieredEvidencePayloadStorage payloadStorage = new TieredEvidencePayloadStorage(noObjectStorage, properties);
        return new DecisionReplayService(queryService, artifactStore, payloadStorage, strategyCodec, jsonMapper,
            List.of(new ScorecardModelExecutor(jsonMapper)));
    }

    private DecisionEvidence evidence(String version) {
        long decisionId = 1000L + (version.charAt(1) - '0');
        StrategyDefinition definition = definition(version);
        CompiledStrategy compiled = new StrategyCompiler().compile(definition);
        String modelContent = modelContent(version);
        Map<String, Object> variables = new TreeMap<>();
        variables.put("baseScore", new BigDecimal("800"));
        variables.put("fraudScore", new BigDecimal("100"));
        String snapshot = jsonMapper.writeValueAsString(variables);

        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(decisionId);
        decision.setSceneCode("CREDIT");
        decision.setRequestId("REQ-REPLAY-" + version);
        decision.setAttemptNo(1);
        decision.setArchiveStatus("ONLINE");
        decision.setRiskResult("PASS");
        decision.setFinalFlag("Y");
        decision.setRiskScore(new BigDecimal("780.0000"));
        decision.setRiskLevel("LOW");
        decision.setStrategyId(1L);
        decision.setStrategyVersion("STRATEGY-" + version);
        decision.setVariableSetVersion("VARIABLES-V1");
        decision.setEngineVersion("ENGINE-1");
        decision.setRuleArtifactHash(compiled.artifactHash());
        decision.setSnapshotUri("");
        decision.setSnapshotHash(EncryptUtils.encryptBySha256(snapshot));

        RiskDecisionNode node = new RiskDecisionNode();
        node.setNodeRecordId(decisionId * 10);
        node.setDecisionId(decisionId);
        node.setAttemptNo(1);
        node.setNodeSeq(1);
        node.setNodeId("POLICY");
        node.setNodeType("RULE_SET");
        List<RiskDecisionFeature> features = variables.entrySet().stream().map(entry -> {
            RiskDecisionFeature feature = new RiskDecisionFeature();
            feature.setDecisionId(decisionId);
            feature.setAttemptNo(1);
            feature.setVariableCode(entry.getKey());
            feature.setDataType("NUMBER");
            feature.setValueNumber((BigDecimal) entry.getValue());
            return feature;
        }).toList();

        String modelInput = "{\"baseScore\":800}";
        RiskDecisionModel model = new RiskDecisionModel();
        model.setDecisionModelId(decisionId * 100);
        model.setDecisionId(decisionId);
        model.setAttemptNo(1);
        model.setCallSeq(1);
        model.setModelCode("FRAUD");
        model.setModelVersion("MODEL-" + version);
        model.setModelVersionId("V1".equals(version) ? 1L : 2L);
        model.setArtifactUri("memory://models/FRAUD/" + version);
        model.setArtifactHash(EncryptUtils.encryptBySha256(modelContent));
        model.setEngineVersion("ENGINE-1");
        model.setInputSummary(modelInput);
        model.setInputUri("");
        model.setInputHash(EncryptUtils.encryptBySha256(modelInput));
        model.setScore(new BigDecimal("V1".equals(version) ? "110.00" : "220.00"));
        model.setRiskLevel("LOW");
        return new DecisionEvidence(decision, List.of(), List.of(node), features, List.of(), List.of(model), List.of());
    }

    private StrategyDefinition definition(String version) {
        Map<String, Object> condition = Map.of("kind", "COMPARISON", "variableCode", "baseScore",
            "valueType", "DECIMAL", "operator", "GE", "operands", List.of(new BigDecimal("650")));
        Map<String, Object> rule = Map.of("ruleCode", "POLICY_PASS", "condition", condition,
            "action", "PASS", "reasonCode", "POLICY_PASS", "riskScore", new BigDecimal("780.0000"),
            "fraudScore", new BigDecimal("100.0000"), "riskGrade", "LOW");
        StrategyNode policy = new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(rule)));
        return new StrategyDefinition("1", "STRATEGY-" + version, "POLICY", List.of(policy), List.of());
    }

    private String strategyContent(String version) {
        return strategyCodec.toJson(definition(version));
    }

    private HistoricalModelArtifact modelArtifact(String version, String content) {
        return new HistoricalModelArtifact("SCORECARD", "1", "VARIABLES-V1", content, "ENGINE-1", true);
    }

    private String modelContent(String version) {
        int base = "V1".equals(version) ? 100 : 200;
        int bin = "V1".equals(version) ? 10 : 20;
        return """
            {"baseScore":%d,"scale":2,"roundingMode":"HALF_UP",
             "variables":[{"code":"baseScore","weight":1,
               "missing":{"action":"USE_SCORE","score":0,"reasonCode":"MISSING"},
               "bins":[{"code":"ALL","lower":0,"upper":1000,"score":%d,"reasonCode":"SCORED"}]}],
             "grades":[{"grade":"LOW","lower":0,"upper":1000}]}
            """.formatted(base, bin);
    }

    private static final class InMemoryArtifactStore implements HistoricalArtifactStore {
        private final Map<String, HistoricalStrategyArtifact> strategies = new HashMap<>();
        private final Map<String, HistoricalModelArtifact> models = new HashMap<>();

        void register(DecisionEvidence evidence, String strategy, HistoricalModelArtifact model) {
            strategies.put(evidence.decision().getStrategyVersion(), new HistoricalStrategyArtifact(strategy, "ENGINE-1"));
            models.put(evidence.models().getFirst().getModelVersion(), model);
        }

        @Override
        public HistoricalStrategyArtifact loadStrategy(RiskDecision decision) {
            HistoricalStrategyArtifact artifact = strategies.get(decision.getStrategyVersion());
            if (artifact == null) {
                throw new ServiceException("原策略制品不存在: " + decision.getStrategyVersion());
            }
            return artifact;
        }

        @Override
        public HistoricalModelArtifact loadModel(RiskDecisionModel evidence) {
            HistoricalModelArtifact artifact = models.get(evidence.getModelVersion());
            if (artifact == null) {
                throw new ServiceException("原模型制品不存在: " + evidence.getModelVersion());
            }
            return artifact;
        }
    }
}
