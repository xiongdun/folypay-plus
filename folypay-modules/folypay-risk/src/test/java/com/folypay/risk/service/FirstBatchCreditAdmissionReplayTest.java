package com.folypay.risk.service;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.core.decision.DecisionOutcome;
import com.folypay.risk.core.decision.DecisionSnapshotCanonicalizer;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.RiskAssessment;
import com.folypay.risk.core.evidence.DecisionEvidence;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.HistoricalArtifactStore;
import com.folypay.risk.core.evidence.HistoricalModelArtifact;
import com.folypay.risk.core.evidence.HistoricalStrategyArtifact;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.ScorecardModelExecutor;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.FirstBatchCreditAdmissionCatalog;
import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyExecutor;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.vo.DecisionReplayReportVo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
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

@DisplayName("首批准入策略与A卡模型历史证据确定性回放")
class FirstBatchCreditAdmissionReplayTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyDefinitionCodec codec = new StrategyDefinitionCodec(jsonMapper);
    private final StrategyCompiler compiler = new StrategyCompiler(jsonMapper);
    private final StrategyAssessmentEvaluator evaluator = new StrategyAssessmentEvaluator(codec, jsonMapper);
    private final ScorecardModelExecutor scorecard = new ScorecardModelExecutor(jsonMapper);

    @Test
    @DisplayName("回滚后仍基于历史V2策略与A卡模型制品回放分层处置、建议值与模型贡献且保持一致")
    void shouldReplayHistoricalEvidenceConsistentlyAfterRollback() {
        Fixture installment = fixture(3001L, installmentVariables());
        Fixture highDtiCash = fixture(3002L, highDtiCashVariables());
        Map<Long, Fixture> fixtures = Map.of(3001L, installment, 3002L, highDtiCash);
        Map<String, String> inputsByHash = new HashMap<>();
        fixtures.values().forEach(item -> inputsByHash.put(EncryptUtils.encryptBySha256(item.modelInput),
            item.modelInput));
        DecisionEvidenceQueryService queryService = mock(DecisionEvidenceQueryService.class);
        when(queryService.getReplayEvidence(3001L)).thenReturn(installment.evidence);
        when(queryService.getReplayEvidence(3002L)).thenReturn(highDtiCash.evidence);
        EvidencePayloadStorage payloadStorage = mock(EvidencePayloadStorage.class);
        when(payloadStorage.load(eq("DB"), anyString(), any(), any()))
            .thenAnswer(inv -> inputsByHash.get(inv.getArgument(3)));
        HistoricalArtifactStore artifactStore = new HistoricalArtifactStore() {
            @Override
            public HistoricalStrategyArtifact loadStrategy(RiskDecision decision) {
                Fixture fixture = fixtures.get(decision.getDecisionId());
                return new HistoricalStrategyArtifact(fixture.definitionJson, "ENGINE-1");
            }

            @Override
            public HistoricalModelArtifact loadModel(RiskDecisionModel evidence) {
                return new HistoricalModelArtifact("SCORECARD", "901", FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION,
                    FirstBatchCreditAdmissionCatalog.scorecardJson(), "ENGINE-1", true);
            }
        };
        DecisionReplayService replayService = new DecisionReplayService(queryService, artifactStore, payloadStorage,
            codec, jsonMapper, List.of(scorecard));

        DecisionReplayReportVo installmentReport = replayService.replay(3001L);
        DecisionReplayReportVo cashReport = replayService.replay(3002L);

        assertAll(
            () -> assertEquals("CONSISTENT", installmentReport.status(),
                () -> installmentReport.differences().toString()),
            () -> assertTrue(installmentReport.consistent()),
            () -> assertEquals("PASS", installmentReport.replayedResult()),
            () -> assertEquals("B", installmentReport.models().getFirst().replayedRiskLevel()),
            () -> assertEquals(List.of("REDUCE_LIMIT"), dispositionCodes(installmentReport.replayedDispositions())),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(installmentReport.replayedSuggestion().getAmount())),
            () -> assertEquals(12, installmentReport.replayedSuggestion().getTerm()),
            () -> assertEquals(0, new BigDecimal("0.13").compareTo(installmentReport.replayedSuggestion().getRate())),
            () -> assertEquals("V2", installmentReport.strategyVersion()),
            () -> assertEquals(1, installmentReport.models().size()),
            () -> assertTrue(installmentReport.models().getFirst().consistent()),
            () -> assertNotNull(installmentReport.models().getFirst().originalContributionsJson()),
            () -> assertNotNull(installmentReport.models().getFirst().replayedContributionsJson()),
            () -> assertTrue(installmentReport.models().getFirst().originalContributionsJson()
                .contains("bureau_score")),
            () -> assertEquals("CONSISTENT", cashReport.status(), () -> cashReport.differences().toString()),
            () -> assertTrue(cashReport.consistent()),
            () -> assertEquals("PASS", cashReport.replayedResult()),
            () -> assertEquals("C", cashReport.models().getFirst().replayedRiskLevel()),
            () -> assertEquals(List.of("APPROVE_LOW_AMOUNT"), dispositionCodes(cashReport.replayedDispositions())),
            () -> assertEquals(0, new BigDecimal("3000").compareTo(cashReport.replayedSuggestion().getAmount())),
            () -> assertEquals(6, cashReport.replayedSuggestion().getTerm()),
            () -> assertEquals(List.of("A_CARD_SCORE", "LIMIT", "PRICING", "ADMISSION_RULES"),
                cashReport.replayedNodeIds()),
            () -> assertFalse(cashReport.models().isEmpty()),
            () -> assertTrue(cashReport.models().getFirst().consistent())
        );
    }

    private Fixture fixture(long decisionId, Map<String, Object> variables) {
        StrategyDefinition definition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE, FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION, 21L);
        CompiledStrategy compiled = compiler.compile(definition);
        String definitionJson = codec.toJson(definition);
        String scorecardContent = FirstBatchCreditAdmissionCatalog.scorecardJson();
        String modelHash = EncryptUtils.encryptBySha256(scorecardContent);
        ModelMetadata metadata = new ModelMetadata(FirstBatchCreditAdmissionCatalog.MODEL_CODE, "SCORECARD",
            FirstBatchCreditAdmissionCatalog.MODEL_VERSION, "901",
            FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION, modelHash, true,
            FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
        Map<String, Object> modelInputs = new LinkedHashMap<>();
        FirstBatchCreditAdmissionCatalog.MODEL_INPUT_VARIABLES.forEach(
            code -> modelInputs.put(code, variables.get(code)));
        String inputJson = jsonMapper.writeValueAsString(modelInputs);
        ModelExecutionResult modelResult = scorecard.execute(
            new ModelExecutionRequest(metadata, scorecardContent, modelInputs));
        DecisionVersion version = new DecisionVersion(FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION,
            200L, FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION, "local-baseline-v1",
            FirstBatchCreditAdmissionCatalog.ENGINE_VERSION, compiled.artifactHash());
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        List<RiskDecisionNode> nodes = new ArrayList<>();
        List<String> executed = new StrategyExecutor().execute(compiled, variables);
        for (int index = 0; index < executed.size(); index++) {
            String nodeId = executed.get(index);
            StrategyNode node = compiled.node(nodeId);
            RiskDecisionNode nodeEvidence = nodeEvidence(decisionId, nodeId, node.nodeType(), index + 1,
                compiled.artifactHash());
            nodes.add(nodeEvidence);
            switch (node.nodeType()) {
                case "MODEL" -> evaluator.applyModel(node, modelResult, builder);
                case "LIMIT", "PRICING" -> evaluator.applyAmountOrPricing(node, variables, builder);
                case "RULE_SET" -> evaluator.evaluateRules(node, variables, version, builder);
                default -> throw new IllegalStateException("unexpected node: " + nodeId);
            }
        }
        RiskAssessment assessment = evaluator.complete(builder);
        Map<String, Object> snapshot = new TreeMap<>(variables);
        String snapshotJson = DecisionSnapshotCanonicalizer.toJson(jsonMapper, snapshot);
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(decisionId);
        decision.setSceneCode("CREDIT");
        decision.setRequestId("REQ-FIRST-BATCH-" + decisionId);
        decision.setAttemptNo(1);
        decision.setArchiveStatus("ONLINE");
        decision.setRiskResult(assessment.outcome().name());
        decision.setFinalFlag("Y");
        decision.setRiskScore(assessment.riskScore());
        decision.setRiskLevel(assessment.riskGrade());
        decision.setStrategyId(10L);
        decision.setStrategyVersion(FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION);
        decision.setReleaseId(200L);
        decision.setVariableSetVersion(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION);
        decision.setOfflineDataVersion("local-baseline-v1");
        decision.setEngineVersion(FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
        decision.setRuleArtifactHash(compiled.artifactHash());
        decision.setSnapshotUri("");
        decision.setSnapshotHash(EncryptUtils.encryptBySha256(snapshotJson));
        decision.setDispositionJson(jsonMapper.writeValueAsString(new Envelope(assessment.dispositions(),
            assessment.suggestion())));
        decision.setDegradeCode("");
        List<RiskDecisionFeature> features = new ArrayList<>();
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            features.add(feature(decisionId, entry.getKey(), entry.getValue()));
        }
        RiskDecisionNode modelNode = nodes.stream().filter(node -> "MODEL".equals(node.getNodeType()))
            .findFirst().orElseThrow();
        RiskDecisionModel model = new RiskDecisionModel();
        model.setDecisionModelId(decisionId * 100 + 1);
        model.setDecisionId(decisionId);
        model.setNodeRecordId(modelNode.getNodeRecordId());
        model.setAttemptNo(1);
        model.setCallSeq(1);
        model.setModelId(11L);
        model.setModelVersionId(21L);
        model.setModelCode(FirstBatchCreditAdmissionCatalog.MODEL_CODE);
        model.setModelVersion(FirstBatchCreditAdmissionCatalog.MODEL_VERSION);
        model.setArtifactUri(FirstBatchCreditAdmissionCatalog.MODEL_ARTIFACT_URI);
        model.setArtifactHash(modelHash);
        model.setEngineVersion(FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
        model.setInputSummary(inputJson);
        model.setInputUri("");
        model.setInputHash(EncryptUtils.encryptBySha256(inputJson));
        model.setScore(modelResult.score());
        model.setRiskLevel(modelResult.grade());
        model.setModelStatus("SUCCESS");
        model.setReasonCode(modelResult.reasonCodes().isEmpty() ? "" : modelResult.reasonCodes().getFirst());
        model.setContributionJson(jsonMapper.writeValueAsString(modelResult.contributions()));
        model.setDelFlag("0");
        DecisionEvidence evidence = new DecisionEvidence(decision, List.of(), nodes, features, List.of(),
            List.of(model), List.of());
        return new Fixture(evidence, definitionJson, inputJson);
    }

    private RiskDecisionNode nodeEvidence(long decisionId, String nodeId, String nodeType, int seq,
                                          String artifactHash) {
        RiskDecisionNode node = new RiskDecisionNode();
        node.setNodeRecordId(decisionId * 100 + 10 + seq);
        node.setDecisionId(decisionId);
        node.setAttemptNo(1);
        node.setNodeSeq(seq);
        node.setNodeId(nodeId);
        node.setNodeName(nodeId);
        node.setNodeType(nodeType);
        node.setStrategyVersion(FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION);
        node.setRuleArtifactHash(artifactHash);
        node.setExecutionMode("ONLINE");
        node.setNodeStatus("SUCCESS");
        return node;
    }

    private RiskDecisionFeature feature(long decisionId, String code, Object value) {
        RiskDecisionFeature feature = new RiskDecisionFeature();
        feature.setDecisionId(decisionId);
        feature.setAttemptNo(1);
        feature.setVariableCode(code);
        if (value instanceof Boolean flag) {
            feature.setDataType("BOOLEAN");
            feature.setValueBool(flag ? "Y" : "N");
        } else if (value instanceof Number number) {
            feature.setDataType("NUMBER");
            feature.setValueNumber(new BigDecimal(number.toString()));
        } else {
            feature.setDataType("STRING");
            feature.setValueString(String.valueOf(value));
        }
        return feature;
    }

    private Map<String, Object> baseVariables() {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("applyAmount", new BigDecimal("10000"));
        variables.put("productType", "INSTALLMENT");
        variables.put("riskAmountLimit", new BigDecimal("8000"));
        variables.put("baseRate", new BigDecimal("0.12"));
        variables.put("riskPremium", new BigDecimal("0.01"));
        variables.put("bureau_score", new BigDecimal("650"));
        variables.put("debt_to_income_ratio", new BigDecimal("0.30"));
        variables.put("recent_apply_count_7d", BigDecimal.ZERO);
        variables.put("recent_apply_count_30d", BigDecimal.ONE);
        variables.put("recent_apply_amount_30d", new BigDecimal("5000"));
        variables.put("multi_institution_count_30d", BigDecimal.ONE);
        variables.put("device_risk_score", BigDecimal.TEN);
        variables.put("blacklist_hit", false);
        return variables;
    }

    private Map<String, Object> installmentVariables() {
        Map<String, Object> variables = baseVariables();
        variables.put("installment_income_ratio", new BigDecimal("0.45"));
        return variables;
    }

    private Map<String, Object> highDtiCashVariables() {
        Map<String, Object> variables = baseVariables();
        variables.put("productType", "CASH");
        variables.put("debt_to_income_ratio", new BigDecimal("0.50"));
        return variables;
    }

    private List<String> dispositionCodes(List<RemoteRiskDisposition> dispositions) {
        return dispositions.stream().map(RemoteRiskDisposition::getCode).toList();
    }

    private record Envelope(List<RemoteRiskDisposition> dispositions, RemoteRiskSuggestion suggestion) {
    }

    private record Fixture(DecisionEvidence evidence, String definitionJson, String modelInput) {
    }
}
