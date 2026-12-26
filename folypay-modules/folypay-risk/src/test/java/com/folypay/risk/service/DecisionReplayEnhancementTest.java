package com.folypay.risk.service;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.encrypt.annotation.ApiEncrypt;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.core.decision.DecisionSnapshotCanonicalizer;
import com.folypay.risk.core.evidence.DecisionEvidence;
import com.folypay.risk.core.evidence.DecisionEvidenceAssembler;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.HistoricalArtifactStore;
import com.folypay.risk.core.evidence.HistoricalModelArtifact;
import com.folypay.risk.core.evidence.HistoricalStrategyArtifact;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.ScorecardModelExecutor;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.RiskAssessment;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.vo.DecisionReplayReportVo;
import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
import com.folypay.risk.domain.vo.RiskDecisionModelVo;
import com.folypay.risk.domain.vo.RiskDecisionVo;
import com.folypay.risk.controller.RiskDecisionController;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("确定性回放处置/建议/模型贡献/降级与敏感访问控制")
class DecisionReplayEnhancementTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyDefinitionCodec strategyCodec = new StrategyDefinitionCodec(jsonMapper);
    private final StrategyAssessmentEvaluator evaluator = new StrategyAssessmentEvaluator(
        new StrategyDefinitionCodec(jsonMapper), jsonMapper);

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("跨版本回放还原分层处置、建议值、模型贡献与外部降级证据并保持一致")
    void shouldReplayDispositionSuggestionContributionAndDegradeConsistently() {
        Fixture fixture = fixture();
        DecisionReplayReportVo report = replay(fixture);

        assertAll(
            () -> assertEquals("CONSISTENT", report.status(), () -> report.differences().toString()),
            () -> assertTrue(report.consistent()),
            () -> assertEquals(1, report.originalDispositions().size()),
            () -> assertEquals("REDUCE_LIMIT", report.replayedDispositions().getFirst().getCode()),
            () -> assertEquals(0, new BigDecimal("8000").compareTo(report.originalSuggestion().getAmount())),
            () -> assertEquals(12, report.replayedSuggestion().getTerm()),
            () -> assertEquals("DATA_SOURCE_TIMEOUT", report.originalDegradeCode()),
            () -> assertEquals("DATA_SOURCE_TIMEOUT", report.replayedDegradeCode()),
            () -> assertNotNull(report.models().getFirst().originalContributionsJson()),
            () -> assertNotNull(report.models().getFirst().replayedContributionsJson()),
            () -> assertTrue(report.models().getFirst().consistent())
        );

        RiskDecisionDetailVo detail = new DecisionEvidenceAssembler().toDetail(fixture.evidence);
        assertAll(
            () -> assertEquals(1, detail.getDispositions().size()),
            () -> assertEquals("REDUCE_LIMIT", detail.getDispositions().getFirst().getCode()),
            () -> assertEquals(0, new BigDecimal("8000").compareTo(detail.getSuggestion().getAmount())),
            () -> assertEquals(12, detail.getSuggestion().getTerm()),
            () -> assertTrue(detail.getModels().getFirst().getContributionJson().contains("SCORE")),
            () -> assertTrue(detail.getDegrades().stream().anyMatch(item -> "DATA_SOURCE_TIMEOUT".equals(item.code()))),
            () -> assertFalse(detail.getFeatures().isEmpty())
        );
    }

    @Test
    @DisplayName("处置、建议或模型贡献被替换时回放输出明确差异明细")
    void shouldReportDispositionSuggestionAndContributionDifferences() {
        Fixture fixture = fixture();
        RemoteRiskSuggestion altered = new RemoteRiskSuggestion();
        altered.setAmount(new BigDecimal("9999"));
        altered.setTerm(24);
        RiskDecision decision = fixture.evidence.decision();
        decision.setDispositionJson(jsonMapper.writeValueAsString(new Envelope(
            List.of(new com.folypay.risk.api.domain.RemoteRiskDisposition()), altered)));
        fixture.evidence.models().getFirst().setContributionJson("[{\"code\":\"OTHER\",\"weight\":2}]");

        DecisionReplayReportVo report = replay(fixture);

        assertAll(
            () -> assertEquals("DIFFERENT", report.status()),
            () -> assertFalse(report.consistent()),
            () -> assertTrue(report.differences().stream().anyMatch(item -> item.startsWith("DISPOSITION_DIFFERENT"))),
            () -> assertTrue(report.differences().stream().anyMatch(item -> item.startsWith("SUGGESTION_DIFFERENT"))),
            () -> assertTrue(report.differences().stream().anyMatch(item -> item.contains("CONTRIBUTION_DIFFERENT"))),
            () -> assertTrue(report.differences().stream().anyMatch(item -> item.startsWith("MODEL_FRAUD_DIFFERENT")))
        );
    }

    @Test
    @DisplayName("证据详情敏感字段受 risk:decision:sensitive 控制且回放/复评需专用权限")
    void shouldEnforceSensitiveAccessControlOnEvidenceAndReplay() throws Exception {
        Sensitive dispositionSensitive = RiskDecisionVo.class.getDeclaredField("dispositionJson")
            .getAnnotation(Sensitive.class);
        Sensitive contributionSensitive = RiskDecisionModelVo.class.getDeclaredField("contributionJson")
            .getAnnotation(Sensitive.class);
        SaCheckPermission query = RiskDecisionController.class.getMethod("getInfo", Long.class)
            .getAnnotation(SaCheckPermission.class);
        SaCheckPermission replay = RiskDecisionController.class.getMethod("replay", Long.class)
            .getAnnotation(SaCheckPermission.class);
        ApiEncrypt encrypted = RiskDecisionController.class.getMethod("getInfo", Long.class)
            .getAnnotation(ApiEncrypt.class);

        assertAll(
            () -> assertNotNull(dispositionSensitive, "处置JSON缺少敏感访问注解"),
            () -> assertTrue(List.of(dispositionSensitive.perms()).contains("risk:decision:sensitive")),
            () -> assertNotNull(contributionSensitive, "模型贡献JSON缺少敏感访问注解"),
            () -> assertTrue(List.of(contributionSensitive.perms()).contains("risk:decision:sensitive")),
            () -> assertEquals("risk:decision:query", query.value()[0]),
            () -> assertEquals("risk:decision:replay", replay.value()[0]),
            () -> assertNotNull(encrypted)
        );
    }

    private DecisionReplayReportVo replay(Fixture fixture) {
        DecisionEvidenceQueryService queryService = mock(DecisionEvidenceQueryService.class);
        when(queryService.getReplayEvidence(fixture.evidence.decision().getDecisionId()))
            .thenReturn(fixture.evidence);
        EvidencePayloadStorage payloadStorage = mock(EvidencePayloadStorage.class);
        when(payloadStorage.load(eq("DB"), anyString(), any(), any()))
            .thenReturn(fixture.modelInput);
        HistoricalArtifactStore artifactStore = new FakeArtifactStore(fixture.strategyContent, fixture.modelContent);
        DecisionReplayService service = new DecisionReplayService(queryService, artifactStore, payloadStorage,
            strategyCodec, jsonMapper, List.of(new ScorecardModelExecutor(jsonMapper)));
        return service.replay(fixture.evidence.decision().getDecisionId());
    }

    private Fixture fixture() {
        String modelContent = """
            {"baseScore":100,"scale":2,"roundingMode":"HALF_UP",
             "variables":[{"code":"baseScore","weight":1,"missing":{"action":"USE_SCORE","score":0,"reasonCode":"MISSING"},
               "bins":[{"code":"ALL","lower":0,"upper":1000,"score":10,"reasonCode":"SCORE"}]}],
             "grades":[{"grade":"LOW","lower":0,"upper":1000}]}
            """;
        String inputJson = "{\"baseScore\":800}";
        ModelMetadata metadata = new ModelMetadata("FRAUD", "SCORECARD", "MODEL-V1", "VARIABLES-V1", "V1",
            EncryptUtils.encryptBySha256(modelContent), true);
        ModelExecutionResult modelResult = new ScorecardModelExecutor(jsonMapper)
            .execute(new ModelExecutionRequest(metadata, modelContent, Map.of("baseScore", new BigDecimal("800"))));

        Map<String, Object> condition = Map.of("kind", "COMPARISON", "variableCode", "baseScore",
            "valueType", "DECIMAL", "operator", "GE", "operands", List.of(new BigDecimal("650")));
        Map<String, Object> suggestionConfig = new LinkedHashMap<>();
        suggestionConfig.put("amount", new BigDecimal("8000"));
        suggestionConfig.put("term", 12);
        suggestionConfig.put("rate", new BigDecimal("0.12"));
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("ruleCode", "PASS_ADJUST");
        rule.put("condition", condition);
        rule.put("action", "PASS");
        rule.put("reasonCode", "PASS_ADJUST");
        rule.put("riskScore", new BigDecimal("780.0000"));
        rule.put("riskGrade", "LOW");
        rule.put("dispositions", List.of(Map.of("code", "REDUCE_LIMIT", "priority", 1,
            "parameters", Map.of("amount", 8000))));
        rule.put("suggestion", suggestionConfig);
        StrategyNode policy = new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(rule)));
        StrategyNode score = new StrategyNode("SCORE", "MODEL", Map.of("modelVersionId", 11L,
            "scoreTarget", "FRAUD", "action", "NONE"));
        StrategyDefinition definition = new StrategyDefinition("1", "STRATEGY-V1", "POLICY",
            List.of(policy, score), List.of(new com.folypay.risk.core.strategy.StrategyEdge("POLICY", "SCORE", null)));
        CompiledStrategy compiled = new StrategyCompiler(jsonMapper).compile(definition);

        Map<String, Object> variables = new TreeMap<>();
        variables.put("baseScore", new BigDecimal("800"));
        String snapshot = jsonMapper.writeValueAsString(variables);
        DecisionVersion version = new DecisionVersion("STRATEGY-V1", 1L, "VARIABLES-V1", "OFFLINE-V1", "ENGINE-1",
            compiled.artifactHash());
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        evaluator.evaluateRules(policy, variables, version, builder);
        RiskAssessment baseline = evaluator.complete(builder);

        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(2001L);
        decision.setSceneCode("CREDIT");
        decision.setRequestId("REQ-REPLAY-ENH");
        decision.setAttemptNo(1);
        decision.setArchiveStatus("ONLINE");
        decision.setRiskResult("PASS");
        decision.setFinalFlag("Y");
        decision.setRiskScore(new BigDecimal("780.0000"));
        decision.setRiskLevel("LOW");
        decision.setStrategyId(1L);
        decision.setStrategyVersion("STRATEGY-V1");
        decision.setVariableSetVersion("VARIABLES-V1");
        decision.setEngineVersion("ENGINE-1");
        decision.setRuleArtifactHash(compiled.artifactHash());
        decision.setSnapshotUri("");
        decision.setSnapshotHash(EncryptUtils.encryptBySha256(snapshot));
        decision.setDispositionJson(jsonMapper.writeValueAsString(new Envelope(baseline.dispositions(),
            baseline.suggestion())));
        decision.setDegradeCode("DATA_SOURCE_TIMEOUT");

        RiskDecisionNode policyNode = new RiskDecisionNode();
        policyNode.setDecisionId(2001L);
        policyNode.setAttemptNo(1);
        policyNode.setNodeSeq(1);
        policyNode.setNodeId("POLICY");
        policyNode.setNodeType("RULE_SET");
        policyNode.setDegradeCode("DATA_SOURCE_TIMEOUT");
        policyNode.setDegradeSource("EXTERNAL_DATA");
        RiskDecisionNode scoreNode = new RiskDecisionNode();
        scoreNode.setDecisionId(2001L);
        scoreNode.setAttemptNo(1);
        scoreNode.setNodeSeq(2);
        scoreNode.setNodeId("SCORE");
        scoreNode.setNodeType("MODEL");

        RiskDecisionFeature baseScoreFeature = feature(2001L, "baseScore", new BigDecimal("800"));
        RiskDecisionModel model = new RiskDecisionModel();
        model.setDecisionModelId(200101L);
        model.setDecisionId(2001L);
        model.setAttemptNo(1);
        model.setCallSeq(1);
        model.setModelCode("FRAUD");
        model.setModelVersion("MODEL-V1");
        model.setModelVersionId(11L);
        model.setArtifactUri("memory://models/FRAUD/V1");
        model.setArtifactHash(EncryptUtils.encryptBySha256(modelContent));
        model.setEngineVersion("ENGINE-1");
        model.setInputSummary(inputJson);
        model.setInputUri("");
        model.setInputHash(EncryptUtils.encryptBySha256(inputJson));
        model.setScore(modelResult.score());
        model.setRiskLevel(modelResult.grade());
        model.setContributionJson(jsonMapper.writeValueAsString(modelResult.contributions()));
        model.setModelStatus("SUCCESS");

        DecisionEvidence evidence = new DecisionEvidence(decision, List.of(), List.of(policyNode, scoreNode),
            List.of(baseScoreFeature), List.of(), List.of(model), List.of());
        return new Fixture(evidence, strategyCodec.toJson(definition), modelContent, inputJson);
    }

    private RiskDecisionFeature feature(Long decisionId, String code, BigDecimal value) {
        RiskDecisionFeature feature = new RiskDecisionFeature();
        feature.setDecisionId(decisionId);
        feature.setAttemptNo(1);
        feature.setVariableCode(code);
        feature.setDataType("NUMBER");
        feature.setValueNumber(value);
        return feature;
    }

    private record Envelope(List<com.folypay.risk.api.domain.RemoteRiskDisposition> dispositions,
                            com.folypay.risk.api.domain.RemoteRiskSuggestion suggestion) {
    }

    private record Fixture(DecisionEvidence evidence, String strategyContent, String modelContent,
                           String modelInput) {
    }

    private static final class FakeArtifactStore implements HistoricalArtifactStore {
        private final String strategyContent;
        private final String modelContent;

        private FakeArtifactStore(String strategyContent, String modelContent) {
            this.strategyContent = strategyContent;
            this.modelContent = modelContent;
        }

        @Override
        public HistoricalStrategyArtifact loadStrategy(RiskDecision decision) {
            return new HistoricalStrategyArtifact(strategyContent, "ENGINE-1");
        }

        @Override
        public HistoricalModelArtifact loadModel(RiskDecisionModel evidence) {
            return new HistoricalModelArtifact("SCORECARD", "1", "VARIABLES-V1", modelContent, "ENGINE-1", true);
        }
    }
}
