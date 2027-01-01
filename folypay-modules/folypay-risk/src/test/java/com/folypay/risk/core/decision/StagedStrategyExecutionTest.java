package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StageAssessment;
import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRuntimeRelease;
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.ModelInvocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("单策略阶段执行、门控跳过与阶段结论证据")
class StagedStrategyExecutionTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyCompiler compiler = new StrategyCompiler(jsonMapper);
    private final StrategyAssessmentEvaluator evaluator =
        new StrategyAssessmentEvaluator(new StrategyDefinitionCodec(jsonMapper), jsonMapper);
    private final IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
    private final IRiskListEntryService listService = mock(IRiskListEntryService.class);
    private final ModelInvocationService modelService = mock(ModelInvocationService.class);
    private final ReleasedDecisionStrategyExecutor executor = new ReleasedDecisionStrategyExecutor(
        releaseService, listService, modelService, evaluator, jsonMapper);
    private final AtomicInteger modelCalls = new AtomicInteger();

    @BeforeEach
    void setUp() {
        when(listService.matchEffective(any(), any(), any(), any()))
            .thenReturn(RiskListMatchResultVo.available(List.of()));
        when(releaseService.executeDecision(any(), any())).thenAnswer(invocation -> {
            StrategyExecutionSession fixed = invocation.getArgument(0);
            return fixed.execute(invocation.getArgument(1));
        });
        when(modelService.execute(any())).thenAnswer(invocation -> {
            modelCalls.incrementAndGet();
            ModelMetadata metadata = new ModelMetadata("A_CARD", "SCORECARD", "V1", "VS1", "VS2",
                "a".repeat(64), true);
            ModelExecutionResult result = new ModelExecutionResult(metadata, new BigDecimal("650"), "B",
                List.of("A_CARD_SCORED"), List.of());
            RiskDecisionModel evidence = new RiskDecisionModel();
            evidence.setModelCode("A_CARD");
            evidence.setModelVersion("V1");
            evidence.setModelVersionId(501L);
            evidence.setCallSeq(1);
            evidence.setArtifactHash("a".repeat(64));
            evidence.setModelStatus("SUCCESS");
            return new ModelInvocationResult(result, evidence);
        });
    }

    @Test
    @DisplayName("反欺诈阶段拒绝时授信阶段全部节点跳过、模型零调用且不泄漏授信建议")
    void shouldSkipCreditStageWhenFraudRejects() {
        modelCalls.set(0);
        DecisionContext context = execute(Map.of("fraudReject", BigDecimal.ONE, "creditReject", BigDecimal.ZERO));

        List<String> creditSkipCodes = context.getStrategyNodes().stream()
            .filter(node -> "credit_rule".equals(node.getNodeId()) || "credit_model".equals(node.getNodeId()))
            .map(RiskDecisionNode::getDegradeCode).toList();

        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, context.getAssessment().outcome()),
            () -> assertEquals(List.of("FRAUD_REJECT"), context.getAssessment().reasonCodes()),
            () -> assertEquals("REJECT", context.getStageAssessments().get(0).verdict()),
            () -> assertEquals("SKIPPED", context.getStageAssessments().get(1).verdict()),
            () -> assertEquals(new java.util.HashSet<>(List.of("credit_rule", "credit_model")),
                new java.util.HashSet<>(context.getStageAssessments().get(1).skippedNodeIds())),
            () -> assertEquals(2, creditSkipCodes.size()),
            () -> assertTrue(creditSkipCodes.stream().allMatch("STAGE_GATE_BLOCKED"::equals)),
            () -> assertEquals(0, modelCalls.get()),
            () -> assertNull(context.getAssessment().suggestAmount()),
            () -> assertTrue(context.getRuleHits().stream().noneMatch(hit ->
                hit.getRuleCode().startsWith("CREDIT_"))),
            () -> assertTrue(context.getStrategyNodes().stream()
                .filter(node -> "credit_rule".equals(node.getNodeId()) || "credit_model".equals(node.getNodeId()))
                .allMatch(node -> "SKIPPED".equals(node.getNodeStatus())
                    && "STAGE_GATE".equals(node.getDegradeSource())
                    && node.getImpactScope().contains("\"actualVerdict\":\"REJECT\""))),
            () -> assertEquals(0, context.getModelResults().size())
        );
    }

    @Test
    @DisplayName("反欺诈阶段人工时授信阶段同样跳过且决策保持人工")
    void shouldSkipCreditStageWhenFraudManual() {
        modelCalls.set(0);
        DecisionContext context = execute(Map.of("fraudManual", BigDecimal.ONE));

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, context.getAssessment().outcome()),
            () -> assertEquals("MANUAL", context.getStageAssessments().get(0).verdict()),
            () -> assertEquals("SKIPPED", context.getStageAssessments().get(1).verdict()),
            () -> assertEquals(0, modelCalls.get()),
            () -> assertNull(context.getAssessment().riskScore()),
            () -> assertTrue(context.getStageAssessments().get(1).gateBlockedNodes().stream()
                .allMatch(detail -> "MANUAL".equals(detail.get("actualVerdict"))
                    && List.of("PASS").equals(detail.get("allowedVerdicts"))))
        );
    }

    @Test
    @DisplayName("反欺诈通过后执行授信阶段并保留授信拒绝、通过结论")
    void shouldExecuteCreditStageAfterFraudPass() {
        modelCalls.set(0);
        DecisionContext passed = execute(Map.of());
        DecisionContext creditRejected = execute(Map.of("creditReject", BigDecimal.ONE));

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, passed.getAssessment().outcome()),
            () -> assertEquals(List.of("FRAUD", "CREDIT"), passed.getStageAssessments().stream()
                .map(StageAssessment::stage).toList()),
            () -> assertEquals("PASS", passed.getStageAssessments().get(0).verdict()),
            () -> assertEquals("PASS", passed.getStageAssessments().get(1).verdict()),
            () -> assertEquals(0, new BigDecimal("650").compareTo(passed.getAssessment().riskScore())),
            () -> assertTrue(passed.getStageAssessments().get(1).riskScore().compareTo(new BigDecimal("650")) == 0),
            () -> assertEquals(2, modelCalls.get()),
            () -> assertEquals(DecisionOutcome.REJECT, creditRejected.getAssessment().outcome()),
            () -> assertEquals("REJECT", creditRejected.getStageAssessments().get(1).verdict()),
            () -> assertTrue(creditRejected.getStrategyNodes().stream()
                .anyMatch(node -> "credit_rule".equals(node.getNodeId())
                    && "SUCCESS".equals(node.getNodeStatus())))
        );
    }

    @Test
    @DisplayName("阶段局部累加复用优先级与硬限制并同步全局裁决")
    void shouldAccumulateStageLocalVerdictWithPriorityAndHardStop() {
        StrategyAssessmentEvaluator.AssessmentBuilder global = evaluator.builder();
        StrategyAssessmentEvaluator.AssessmentBuilder rejectStage = evaluator.stageBuilder(global, "FRAUD");
        evaluator.evaluateRules(ruleNode("FRAUD", List.of(
            rule("FRAUD_MANUAL", "MANUAL", false, 10),
            rule("FRAUD_REJECT", "REJECT", false, 20))), Map.of(), version(), rejectStage);
        StageAssessment reject = evaluator.completeStage(rejectStage, List.of("FRAUD"), List.of(), List.of());

        StrategyAssessmentEvaluator.AssessmentBuilder passGlobal = evaluator.builder();
        StrategyAssessmentEvaluator.AssessmentBuilder passStage = evaluator.stageBuilder(passGlobal, "CREDIT");
        evaluator.evaluateRules(ruleNode("CREDIT", List.of(rule("CREDIT_PASS", "PASS", false, 1))),
            Map.of(), version(), passStage);
        StageAssessment pass = evaluator.completeStage(passStage, List.of("CREDIT"), List.of(), List.of());

        StrategyAssessmentEvaluator.AssessmentBuilder waitingGlobal = evaluator.builder();
        StrategyAssessmentEvaluator.AssessmentBuilder waitingStage = evaluator.stageBuilder(waitingGlobal, "FRAUD");
        evaluator.evaluateRules(ruleNode("FRAUD", List.of(rule("FRAUD_WAIT", "WAITING_DATA", false, 1))),
            Map.of(), version(), waitingStage);
        StageAssessment waiting = evaluator.completeStage(waitingStage, List.of("FRAUD"), List.of(), List.of());

        StrategyAssessmentEvaluator.AssessmentBuilder hardStopGlobal = evaluator.builder();
        StrategyAssessmentEvaluator.AssessmentBuilder hardStopStage =
            evaluator.stageBuilder(hardStopGlobal, "FRAUD");
        evaluator.evaluateRules(ruleNode("FRAUD", List.of(
            rule("HARD_MANUAL", "MANUAL", true, 1),
            rule("LATE_REJECT", "REJECT", false, 1))), Map.of(), version(), hardStopStage);
        StageAssessment hardStop = evaluator.completeStage(hardStopStage, List.of("FRAUD"), List.of(), List.of());

        assertAll(
            () -> assertEquals("REJECT", reject.verdict()),
            () -> assertEquals(DecisionOutcome.REJECT, evaluator.complete(global).outcome()),
            () -> assertEquals("PASS", pass.verdict()),
            () -> assertEquals(DecisionOutcome.PASS, evaluator.complete(passGlobal).outcome()),
            () -> assertEquals("WAITING_DATA", waiting.verdict()),
            () -> assertEquals(DecisionOutcome.WAITING_DATA, evaluator.complete(waitingGlobal).outcome()),
            () -> assertEquals("MANUAL", hardStop.verdict()),
            () -> assertEquals(DecisionOutcome.MANUAL, evaluator.complete(hardStopGlobal).outcome())
        );
    }

    @Test
    @DisplayName("阶段结论写入 disposition_json.stages 并映射响应 extensions.stageVerdicts，旧 envelope 兼容")
    void shouldMapStagesToDispositionJsonAndResponseExtensions() {
        DecisionContext context = execute(Map.of("fraudReject", BigDecimal.ONE));
        DecisionArbitrator arbitrator = new DecisionArbitrator(new DecisionStateMapper(), jsonMapper);
        arbitrator.arbitrate(context);
        RemoteRiskDecisionVo remote = new DecisionResponseMapper(jsonMapper).toRemote(context.getDecision());

        RiskDecision legacy = new RiskDecision();
        legacy.setDecisionId(2L);
        legacy.setRequestId("REQ-LEGACY");
        legacy.setDispositionJson("{\"dispositions\":[],\"suggestion\":null}");
        RemoteRiskDecisionVo legacyRemote = new DecisionResponseMapper(jsonMapper).toRemote(legacy);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> stageVerdicts =
            (List<Map<String, Object>>) remote.getExtensions().get("stageVerdicts");

        assertAll(
            () -> assertTrue(context.getDecision().getDispositionJson().contains("\"stages\"")),
            () -> assertEquals(2, stageVerdicts.size()),
            () -> assertEquals("FRAUD", stageVerdicts.get(0).get("stage")),
            () -> assertEquals("REJECT", stageVerdicts.get(0).get("verdict")),
            () -> assertEquals("SKIPPED", stageVerdicts.get(1).get("verdict")),
            () -> assertEquals(List.of("credit_model", "credit_rule"), stageVerdicts.get(1).get("skippedNodeIds")),
            () -> assertEquals("REJECT", remote.getRiskResult()),
            () -> assertNull(legacyRemote.getExtensions().get("stageVerdicts"))
        );
    }

    private DecisionContext execute(Map<String, Object> variables) {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setRequestId("REQ-STAGED-" + System.nanoTime());
        request.setSceneCode("CREDIT");
        request.setCustomerId(2001L);
        request.setOccurredAt(LocalDateTime.of(2026, 12, 26, 12, 0));
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(900L);
        decision.setSceneCode("CREDIT");
        decision.setRequestId(request.getRequestId());
        decision.setCustomerId(2001L);
        decision.setDecisionTime(request.getOccurredAt());
        decision.setAttemptNo(1);
        DecisionContext context = new DecisionContext(request, decision);
        CompiledStrategy compiled = compiler.compile(stagedDefinition());
        StrategyRuntimeRelease champion = new StrategyRuntimeRelease(1L, 10L, 100L, compiled.version(),
            compiled.artifactHash(), "CREDIT", "NEW", "ONLINE", "ACTIVE", "APPROVED", null, "", "",
            new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 0, 0), null, compiled);
        StrategyExecutionSession session = new StrategyReleaseSelector().select(List.of(champion), 1L,
            new StrategyRouteContext("CREDIT", 3001L, "APP", "", request.getRequestId(), decision.getDecisionTime()));
        context.setStrategySession(session);
        context.setVersion(new DecisionVersion(compiled.version(), 100L, "VS1", "OFFLINE-V1", "ENGINE-1",
            compiled.artifactHash()));
        Map<String, Object> resolved = new LinkedHashMap<>();
        resolved.put("fraudReject", BigDecimal.ZERO);
        resolved.put("fraudManual", BigDecimal.ZERO);
        resolved.put("creditReject", BigDecimal.ZERO);
        resolved.putAll(variables);
        context.setVariables(resolved);
        executor.execute(context);
        return context;
    }

    private StrategyDefinition stagedDefinition() {
        Map<String, Object> fraudConfig = Map.of("rules", List.of(
            Map.of("ruleCode", "FRAUD_REJECT", "priority", 100, "stopOnHit", "Y", "action", "REJECT",
                "reasonCode", "FRAUD_REJECT", "condition", condition("fraudReject", "GE", 1)),
            Map.of("ruleCode", "FRAUD_MANUAL", "priority", 90, "action", "MANUAL",
                "reasonCode", "FRAUD_MANUAL", "condition", condition("fraudManual", "GE", 1)),
            Map.of("ruleCode", "FRAUD_PASS", "priority", 1, "defaultRow", true, "action", "PASS",
                "reasonCode", "FRAUD_PASS")));
        Map<String, Object> creditConfig = Map.of("rules", List.of(
            Map.of("ruleCode", "CREDIT_REJECT", "priority", 100, "action", "REJECT",
                "reasonCode", "CREDIT_REJECT", "condition", condition("creditReject", "GE", 1)),
            Map.of("ruleCode", "CREDIT_PASS", "priority", 1, "defaultRow", true, "action", "PASS",
                "reasonCode", "CREDIT_PASS")));
        Map<String, Object> modelConfig = new LinkedHashMap<>();
        modelConfig.put("modelVersionId", 501L);
        modelConfig.put("scoreTarget", "RISK");
        modelConfig.put("action", "NONE");
        modelConfig.put("degradePath", "WAITING_DATA");
        modelConfig.put("timeoutMs", 1000);
        return new StrategyDefinition("CREDIT_DEFAULT", "V5", "fraud_rule",
            List.of(StrategyNode.staged("fraud_rule", "RULE_SET", fraudConfig, "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", creditConfig, "CREDIT"),
                StrategyNode.staged("credit_model", "MODEL", modelConfig, "CREDIT")),
            List.of(StrategyEdge.between("credit_rule", "credit_model")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))));
    }

    private StrategyNode ruleNode(String nodeId, List<Map<String, Object>> rules) {
        return new StrategyNode(nodeId, "RULE_SET", Map.of("rules", rules));
    }

    private Map<String, Object> rule(String code, String action, boolean hardStop, int priority) {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("ruleCode", code);
        rule.put("action", action);
        rule.put("reasonCode", code);
        rule.put("priority", priority);
        rule.put("hardStopFlag", hardStop ? "Y" : "N");
        rule.put("defaultRow", true);
        return rule;
    }

    private Map<String, Object> condition(String variable, String operator, int operand) {
        return Map.of("kind", "COMPARISON", "variableCode", variable, "valueType", "DECIMAL",
            "operator", operator, "operands", List.of(new BigDecimal(String.valueOf(operand))));
    }

    private DecisionVersion version() {
        return new DecisionVersion("SV1", 1L, "VS1", "OFFLINE-V1", "ENGINE-1", "a".repeat(64));
    }
}
