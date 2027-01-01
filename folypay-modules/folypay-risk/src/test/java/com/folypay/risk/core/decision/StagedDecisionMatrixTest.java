package com.folypay.risk.core.decision;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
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
import com.folypay.risk.core.strategy.StrategyExecutionSnapshot;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyRegressionReport;
import com.folypay.risk.core.strategy.StrategyRegressionSample;
import com.folypay.risk.core.strategy.StrategyRegressionService;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRuntimeRelease;
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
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
import java.util.ArrayList;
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

@DisplayName("阶段门控结果矩阵：反欺诈×授信组合、跳过不泄漏与回归样本确定性")
class StagedDecisionMatrixTest {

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
            ModelMetadata metadata = new ModelMetadata("SCORECARD", "SCORECARD", "V1", "VS1", "VS2",
                "a".repeat(64), true);
            ModelExecutionResult result = new ModelExecutionResult(metadata, new BigDecimal("650"), "B",
                List.of("SCORECARD_EVALUATED"), List.of());
            RiskDecisionModel evidence = new RiskDecisionModel();
            evidence.setModelCode("SCORECARD");
            evidence.setModelVersion("V1");
            evidence.setModelVersionId(501L);
            evidence.setCallSeq(1);
            evidence.setArtifactHash("a".repeat(64));
            evidence.setModelStatus("SUCCESS");
            return new ModelInvocationResult(result, evidence);
        });
    }

    @Test
    @DisplayName("反欺诈PASS×授信PASS/MANUAL/REJECT/STEP_UP 与反欺诈MANUAL/REJECT/WAITING_DATA全矩阵")
    void shouldEvaluateFullFraudAndCreditMatrixWithoutLeakingSkippedStage() {
        assertCreditPass();
        assertCreditManual();
        assertCreditReject();
        assertCreditStepUp();
        assertFraudBlocksCredit("fraudManual", DecisionOutcome.MANUAL, "FRAUD_MANUAL");
        assertFraudBlocksCredit("fraudReject", DecisionOutcome.REJECT, "FRAUD_REJECT");
        assertFraudBlocksCredit("fraudWaiting", DecisionOutcome.WAITING_DATA, "FRAUD_WAITING_DATA");
    }

    @Test
    @DisplayName("覆盖反欺诈×授信组合的阶段回归样本可确定性重放并通过")
    void shouldReplayStagedMatrixRegressionSamplesDeterministically() {
        StrategyRegressionService regression = new StrategyRegressionService(jsonMapper, null, List.of());
        CompiledStrategy compiled = compiler.compile(ruleOnlyMatrixDefinition());
        List<Map<String, Object>> cases = List.of(
            Map.of(),
            Map.of("creditManual", BigDecimal.ONE),
            Map.of("creditReject", BigDecimal.ONE),
            Map.of("creditStepUp", BigDecimal.ONE),
            Map.of("fraudManual", BigDecimal.ONE),
            Map.of("fraudReject", BigDecimal.ONE),
            Map.of("fraudWaiting", BigDecimal.ONE));
        List<StrategyRegressionSample> samples = new ArrayList<>();
        for (int index = 0; index < cases.size(); index++) {
            Map<String, Object> variables = new LinkedHashMap<>();
            variables.put("applyAmount", new BigDecimal("10000"));
            variables.put("riskAmountLimit", new BigDecimal("8000"));
            variables.put("fraudReject", BigDecimal.ZERO);
            variables.put("fraudManual", BigDecimal.ZERO);
            variables.put("fraudWaiting", BigDecimal.ZERO);
            variables.put("creditReject", BigDecimal.ZERO);
            variables.put("creditManual", BigDecimal.ZERO);
            variables.put("creditStepUp", BigDecimal.ZERO);
            variables.putAll(cases.get(index));
            StrategyExecutionSnapshot snapshot = regression.execute(compiled, variables);
            if (variables.get("fraudReject").equals(BigDecimal.ONE)) {
                assertEquals(DecisionOutcome.REJECT.name(), snapshot.outcome());
                assertEquals("SKIPPED", snapshot.stages().get(1).verdict());
                assertNull(snapshot.suggestAmount());
                assertTrue(snapshot.dispositions().stream().noneMatch(code -> "STEP_UP".equals(code)
                    || "CREDIT_REJECT".equals(code)));
            }
            if (variables.get("creditStepUp").equals(BigDecimal.ONE)) {
                assertTrue(snapshot.dispositions().contains("STEP_UP"));
            }
            samples.add(StrategyRegressionSample.fromSnapshot("MATRIX-" + index, variables, snapshot));
        }

        StrategyRegressionReport report = regression.regress(compiled, samples, BigDecimal.ZERO);

        assertAll(
            () -> assertTrue(report.passed(), () -> "回归差异: " + report.differences()),
            () -> assertEquals(7, report.sampleCount()),
            () -> assertTrue(report.differences().isEmpty())
        );
    }

    private void assertCreditPass() {
        modelCalls.set(0);
        DecisionContext context = execute(Map.of());
        StageAssessment fraud = context.getStageAssessments().get(0);
        StageAssessment credit = context.getStageAssessments().get(1);
        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, context.getAssessment().outcome()),
            () -> assertEquals("PASS", fraud.verdict()),
            () -> assertEquals("PASS", credit.verdict()),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().fraudScore())),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().riskScore())),
            () -> assertEquals(0, new BigDecimal("8000").compareTo(context.getAssessment().suggestAmount())),
            () -> assertEquals(2, modelCalls.get()),
            () -> assertTrue(context.getAssessment().reasonCodes().contains("FRAUD_PASS")),
            () -> assertTrue(context.getAssessment().reasonCodes().contains("CREDIT_PASS"))
        );
    }

    private void assertCreditManual() {
        modelCalls.set(0);
        DecisionContext context = execute(Map.of("creditManual", BigDecimal.ONE));
        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, context.getAssessment().outcome()),
            () -> assertEquals("PASS", context.getStageAssessments().get(0).verdict()),
            () -> assertEquals("MANUAL", context.getStageAssessments().get(1).verdict()),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().fraudScore())),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().riskScore())),
            () -> assertEquals(2, modelCalls.get()),
            () -> assertTrue(context.getAssessment().reasonCodes().contains("CREDIT_MANUAL")),
            () -> assertTrue(context.getStrategyNodes().stream().anyMatch(node ->
                "credit_rule".equals(node.getNodeId()) && "SUCCESS".equals(node.getNodeStatus())))
        );
    }

    private void assertCreditReject() {
        modelCalls.set(0);
        DecisionContext context = execute(Map.of("creditReject", BigDecimal.ONE));
        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, context.getAssessment().outcome()),
            () -> assertEquals("REJECT", context.getStageAssessments().get(1).verdict()),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().fraudScore())),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().riskScore())),
            () -> assertEquals(2, modelCalls.get()),
            () -> assertTrue(context.getAssessment().reasonCodes().contains("CREDIT_REJECT"))
        );
    }

    private void assertCreditStepUp() {
        modelCalls.set(0);
        DecisionContext context = execute(Map.of("creditStepUp", BigDecimal.ONE));
        var dispositions = context.getAssessment().dispositions().stream()
            .map(disposition -> disposition.getCode()).toList();
        var stepUp = context.getAssessment().dispositions().stream()
            .filter(disposition -> "STEP_UP".equals(disposition.getCode())).findFirst().orElseThrow();
        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, context.getAssessment().outcome()),
            () -> assertEquals("MANUAL", context.getStageAssessments().get(1).verdict()),
            () -> assertTrue(dispositions.contains("STEP_UP")),
            () -> assertEquals(List.of("LIVENESS", "FACE_MATCH"), stepUp.getRequiredVerifications()),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().fraudScore())),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().riskScore())),
            () -> assertEquals(2, modelCalls.get()),
            () -> assertTrue(context.getAssessment().reasonCodes().contains("CREDIT_STEP_UP"))
        );
    }

    private void assertFraudBlocksCredit(String variable, DecisionOutcome outcome, String reasonCode) {
        modelCalls.set(0);
        DecisionContext context = execute(Map.of(variable, BigDecimal.ONE));
        StageAssessment fraud = context.getStageAssessments().get(0);
        StageAssessment credit = context.getStageAssessments().get(1);
        assertAll(
            () -> assertEquals(outcome, context.getAssessment().outcome()),
            () -> assertEquals(outcome.name(), fraud.verdict()),
            () -> assertEquals("SKIPPED", credit.verdict()),
            () -> assertEquals(List.of("STAGE_GATE_BLOCKED"), credit.reasonCodes()),
            () -> assertEquals(0, new BigDecimal("650").compareTo(context.getAssessment().fraudScore())),
            () -> assertNull(context.getAssessment().riskScore()),
            () -> assertNull(context.getAssessment().suggestAmount()),
            () -> assertNull(context.getAssessment().suggestRate()),
            () -> assertEquals(1, modelCalls.get()),
            () -> assertTrue(context.getAssessment().reasonCodes().contains(reasonCode)),
            () -> assertFalse(context.getAssessment().reasonCodes().stream().anyMatch(code -> code.startsWith("CREDIT_"))),
            () -> assertFalse(context.getAssessment().dispositions().stream().anyMatch(disposition ->
                "STEP_UP".equals(disposition.getCode()) || "REJECT".equals(disposition.getCode())
                    && "CREDIT_REJECT".equals(disposition.getReasonCode()))),
            () -> assertFalse(context.getRuleHits().stream().anyMatch(hit -> hit.getRuleCode().startsWith("CREDIT_"))),
            () -> assertTrue(context.getStageAssessments().get(1).gateBlockedNodes().stream()
                .allMatch(detail -> outcome.name().equals(detail.get("actualVerdict"))
                    && List.of("PASS").equals(detail.get("allowedVerdicts"))))
        );
    }

    private DecisionContext execute(Map<String, Object> variables) {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setRequestId("REQ-MATRIX-" + System.nanoTime());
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
        CompiledStrategy compiled = compiler.compile(matrixDefinition());
        StrategyRuntimeRelease champion = new StrategyRuntimeRelease(1L, 10L, 100L, compiled.version(),
            compiled.artifactHash(), "CREDIT", "NEW", "ONLINE", "ACTIVE", "APPROVED", null, "", "",
            new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 0, 0), null, compiled);
        StrategyExecutionSession session = new StrategyReleaseSelector().select(List.of(champion), 1L,
            new StrategyRouteContext("CREDIT", 3001L, "APP", "", request.getRequestId(), decision.getDecisionTime()));
        context.setStrategySession(session);
        context.setVersion(new DecisionVersion(compiled.version(), 100L, "VS1", "OFFLINE-V1", "ENGINE-1",
            compiled.artifactHash()));
        Map<String, Object> resolved = defaultVariables();
        resolved.putAll(variables);
        context.setVariables(resolved);
        executor.execute(context);
        return context;
    }

    private Map<String, Object> defaultVariables() {
        Map<String, Object> resolved = new LinkedHashMap<>();
        resolved.put("applyAmount", new BigDecimal("10000"));
        resolved.put("riskAmountLimit", new BigDecimal("8000"));
        resolved.put("fraudReject", BigDecimal.ZERO);
        resolved.put("fraudManual", BigDecimal.ZERO);
        resolved.put("fraudWaiting", BigDecimal.ZERO);
        resolved.put("creditReject", BigDecimal.ZERO);
        resolved.put("creditManual", BigDecimal.ZERO);
        resolved.put("creditStepUp", BigDecimal.ZERO);
        return resolved;
    }

    private StrategyDefinition matrixDefinition() {
        Map<String, Object> modelConfig = new LinkedHashMap<>();
        modelConfig.put("modelVersionId", 501L);
        modelConfig.put("action", "NONE");
        modelConfig.put("degradePath", "WAITING_DATA");
        modelConfig.put("timeoutMs", 1000);
        Map<String, Object> fraudModelConfig = new LinkedHashMap<>(modelConfig);
        fraudModelConfig.put("scoreTarget", "FRAUD");
        Map<String, Object> creditModelConfig = new LinkedHashMap<>(modelConfig);
        creditModelConfig.put("scoreTarget", "RISK");
        Map<String, Object> limitConfig = Map.of("amountVariable", "applyAmount",
            "limitVariable", "riskAmountLimit");
        return new StrategyDefinition("CREDIT_DEFAULT", "V6", "fraud_rule",
            List.of(StrategyNode.staged("fraud_rule", "RULE_SET", fraudRules(), "FRAUD"),
                StrategyNode.staged("fraud_model", "MODEL", fraudModelConfig, "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", creditRules(), "CREDIT"),
                StrategyNode.staged("credit_model", "MODEL", creditModelConfig, "CREDIT"),
                StrategyNode.staged("credit_limit", "LIMIT", limitConfig, "CREDIT")),
            List.of(StrategyEdge.between("fraud_rule", "fraud_model"),
                StrategyEdge.between("credit_rule", "credit_model"),
                StrategyEdge.between("credit_model", "credit_limit")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))));
    }

    private StrategyDefinition ruleOnlyMatrixDefinition() {
        return new StrategyDefinition("CREDIT_DEFAULT", "V7", "fraud_rule",
            List.of(StrategyNode.staged("fraud_rule", "RULE_SET", fraudRules(), "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", creditRules(), "CREDIT"),
                StrategyNode.staged("credit_limit", "LIMIT",
                    Map.of("amountVariable", "applyAmount", "limitVariable", "riskAmountLimit"), "CREDIT")),
            List.of(),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))));
    }

    private Map<String, Object> fraudRules() {
        return Map.of("rules", List.of(
            Map.of("ruleCode", "FRAUD_REJECT", "priority", 100, "stopOnHit", "Y", "action", "REJECT",
                "reasonCode", "FRAUD_REJECT", "condition", condition("fraudReject")),
            Map.of("ruleCode", "FRAUD_MANUAL", "priority", 90, "action", "MANUAL",
                "reasonCode", "FRAUD_MANUAL", "condition", condition("fraudManual")),
            Map.of("ruleCode", "FRAUD_WAITING_DATA", "priority", 80, "action", "WAITING_DATA",
                "reasonCode", "FRAUD_WAITING_DATA", "condition", condition("fraudWaiting")),
            Map.of("ruleCode", "FRAUD_PASS", "priority", 1, "defaultRow", true, "action", "PASS",
                "reasonCode", "FRAUD_PASS")));
    }

    private Map<String, Object> creditRules() {
        return Map.of("rules", List.of(
            Map.of("ruleCode", "CREDIT_REJECT", "priority", 100, "action", "REJECT",
                "reasonCode", "CREDIT_REJECT", "condition", condition("creditReject")),
            Map.of("ruleCode", "CREDIT_MANUAL", "priority", 90, "action", "MANUAL",
                "reasonCode", "CREDIT_MANUAL", "condition", condition("creditManual")),
            Map.of("ruleCode", "CREDIT_STEP_UP", "priority", 80, "action", "MANUAL",
                "reasonCode", "CREDIT_STEP_UP", "condition", condition("creditStepUp"),
                "dispositions", List.of(Map.of("code", "STEP_UP", "priority", 10,
                    "description", "授信阶段加验", "requiredVerifications", List.of("LIVENESS", "FACE_MATCH")))),
            Map.of("ruleCode", "CREDIT_PASS", "priority", 1, "defaultRow", true, "action", "PASS",
                "reasonCode", "CREDIT_PASS")));
    }

    private Map<String, Object> condition(String variable) {
        return Map.of("kind", "COMPARISON", "variableCode", variable, "valueType", "DECIMAL",
            "operator", "GE", "operands", List.of(BigDecimal.ONE));
    }
}
