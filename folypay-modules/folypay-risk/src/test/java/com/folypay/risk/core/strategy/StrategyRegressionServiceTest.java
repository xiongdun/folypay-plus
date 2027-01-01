package com.folypay.risk.core.strategy;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.LogicalCondition;
import com.folypay.risk.core.rule.LogicalOperator;
import com.folypay.risk.core.rule.ValueType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("策略历史样本回归与定义编解码")
class StrategyRegressionServiceTest {

    private final StrategyCompiler compiler = new StrategyCompiler();
    private final StrategyExecutor executor = new StrategyExecutor();
    private final StrategyRegressionService regressionService = new StrategyRegressionService();
    private final StrategyDefinitionCodec codec = new StrategyDefinitionCodec();

    @BeforeAll
    static void initializeJson() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("差异越界报告包含样本明细且不能通过门禁")
    void shouldRejectDifferenceAboveApprovedThreshold() {
        CompiledStrategy baseline = definition("V1", "100");
        CompiledStrategy candidate = definition("V2", "200");
        List<StrategyRegressionSample> samples = List.of(sample("S1", "150", baseline),
            sample("S2", "50", baseline));

        StrategyRegressionReport rejected = regressionService.regress(candidate, samples, BigDecimal.ZERO);
        StrategyRegressionReport approved = regressionService.regress(candidate, samples, new BigDecimal("0.5"));

        assertAll(
            () -> assertFalse(rejected.passed()),
            () -> assertEquals(1, rejected.differenceCount()),
            () -> assertEquals("S1", rejected.differences().getFirst().sampleId()),
            () -> assertEquals(List.of("A", "C"), rejected.differences().getFirst().expectedNodeIds()),
            () -> assertEquals(List.of("A", "B"), rejected.differences().getFirst().actualNodeIds()),
            () -> assertTrue(approved.passed())
        );
    }

    @Test
    @DisplayName("JSON编解码保留结构化条件且重新编译哈希一致")
    void shouldRoundTripDefinitionWithoutChangingArtifact() {
        StrategyDefinition source = new StrategyDefinition("risk", "V1", "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT"),
                StrategyNode.of("C", "LIMIT")),
            List.of(new StrategyEdge("A", "B", condition("100.00")),
                new StrategyEdge("A", "C", LogicalCondition.of(LogicalOperator.NOT, condition("100.00")))));
        CompiledStrategy original = compiler.compile(source);

        String json = codec.toJson(source);
        CompiledStrategy restored = compiler.compile(codec.parse(json));

        assertEquals(original.artifactHash(), restored.artifactHash());
        assertEquals(original.normalizedContent(), restored.normalizedContent());
    }

    @Test
    @DisplayName("真实回归比较结论、评分、建议值、原因码与命中规则并输出明细")
    void shouldCompareRealExecutionOutputsAndBlockAboveThreshold() {
        CompiledStrategy baseline = policyStrategy("V1", "PASS", "PASS_RULE", "700", "5000", "0.18", 6);
        CompiledStrategy candidate = policyStrategy("V2", "REJECT", "REJECT_RULE", "700", "5000", "0.18", 6);
        Map<String, Object> variables = Map.of("baseScore", new BigDecimal("700"));
        StrategyRegressionSample sample = StrategyRegressionSample.fromSnapshot("S1", variables,
            regressionService.execute(baseline, variables));

        StrategyRegressionReport rejected = regressionService.regress(candidate, List.of(sample), BigDecimal.ZERO);
        StrategyRegressionDifference diff = rejected.differences().getFirst();

        assertAll(
            () -> assertFalse(rejected.passed()),
            () -> assertEquals("OUTCOME", diff.diffFields().getFirst()),
            () -> assertEquals("PASS", diff.expectedOutcome()),
            () -> assertEquals("REJECT", diff.actualOutcome()),
            () -> assertEquals(List.of("PASS_RULE"), diff.expectedHitRules()),
            () -> assertEquals(List.of("REJECT_RULE"), diff.actualHitRules()),
            () -> assertEquals(List.of("PASS_RULE"), diff.expectedReasonCodes()),
            () -> assertEquals(List.of("REJECT_RULE"), diff.actualReasonCodes()),
            () -> assertTrue(diff.diffFields().contains("HIT_RULES"))
        );
    }

    @Test
    @DisplayName("含名单外部依赖节点的策略可按历史快照执行回归")
    void shouldRegressStrategyWithListBoundaryNode() {
        Map<String, Object> rule = Map.of("ruleCode", "PASS", "action", "PASS", "reasonCode", "PASS",
            "condition", Map.of("kind", "COMPARISON", "variableCode", "listScore", "valueType", "DECIMAL",
                "operator", "LT", "operands", List.of("20")));
        CompiledStrategy strategy = compiler.compile(new StrategyDefinition("fraud", "V1", "LIST",
            List.of(new StrategyNode("LIST", "LIST", Map.of("degradePath", "MANUAL")),
                new StrategyNode("RULES", "RULE_SET", Map.of("rules", List.of(rule)))),
            List.of(StrategyEdge.between("LIST", "RULES"))));
        Map<String, Object> variables = Map.of("listScore", new BigDecimal("10"));

        StrategyExecutionSnapshot snapshot = regressionService.execute(strategy, variables);

        assertAll(
            () -> assertEquals(List.of("LIST", "RULES"), snapshot.executedNodeIds()),
            () -> assertEquals("PASS", snapshot.outcome()),
            () -> assertTrue(regressionService.regress(strategy, List.of(
                new StrategyRegressionSample("S1", variables, List.of("LIST", "RULES"))),
                BigDecimal.ZERO).passed())
        );
    }

    @Test
    @DisplayName("仅评分漂移在批准差异率内允许继续发布并保留差异统计")
    void shouldAllowScoreDriftWithinApprovedTolerance() {
        CompiledStrategy baseline = policyStrategy("V1", "PASS", "PASS_RULE", "700", "5000", "0.18", 6);
        CompiledStrategy candidate = policyStrategy("V2", "PASS", "PASS_RULE", "690", "5000", "0.18", 6);
        Map<String, Object> variables = Map.of("baseScore", new BigDecimal("700"));
        StrategyRegressionSample sample = StrategyRegressionSample.fromSnapshot("S1", variables,
            regressionService.execute(baseline, variables));

        StrategyRegressionReport rejected = regressionService.regress(candidate, List.of(sample), BigDecimal.ZERO);
        StrategyRegressionReport tolerated = regressionService.regress(candidate, List.of(sample), BigDecimal.ONE);

        assertAll(
            () -> assertFalse(rejected.passed()),
            () -> assertTrue(rejected.differences().getFirst().diffFields().contains("RISK_SCORE")),
            () -> assertEquals("PASS", rejected.differences().getFirst().expectedOutcome()),
            () -> assertEquals("PASS", rejected.differences().getFirst().actualOutcome()),
            () -> assertEquals(0, new BigDecimal("690").compareTo(
                rejected.differences().getFirst().actualRiskScore())),
            () -> assertTrue(tolerated.passed()),
            () -> assertEquals(1, tolerated.differenceCount()),
            () -> assertTrue(tolerated.differences().getFirst().diffFields().contains("RISK_SCORE"))
        );
    }

    @Test
    @DisplayName("新旧版本同时真实执行并比较输出差异")
    void shouldExecuteBaselineAndCandidateTogether() {
        CompiledStrategy baseline = policyStrategy("V1", "PASS", "PASS_RULE", "700", "5000", "0.18", 6);
        CompiledStrategy candidate = policyStrategy("V2", "PASS", "PASS_RULE", "700", "4000", "0.20", 6);
        Map<String, Object> variables = Map.of("baseScore", new BigDecimal("700"));
        StrategyRegressionSample legacy = new StrategyRegressionSample("S1", variables, List.of("POLICY"));

        StrategyRegressionReport report = regressionService.regress(candidate, baseline, List.of(legacy),
            BigDecimal.ZERO);

        assertAll(
            () -> assertFalse(report.passed()),
            () -> assertEquals(1, report.differenceCount()),
            () -> assertTrue(report.differences().getFirst().diffFields().contains("SUGGEST_AMOUNT")),
            () -> assertTrue(report.differences().getFirst().diffFields().contains("SUGGEST_RATE")),
            () -> assertEquals(0, new BigDecimal("5000").compareTo(
                report.differences().getFirst().expectedSuggestAmount())),
            () -> assertEquals(0, new BigDecimal("4000").compareTo(
                report.differences().getFirst().actualSuggestAmount()))
        );
    }

    @Test
    @DisplayName("含阶段策略回归输出阶段结论与门控跳过节点差异并可确定性重现")
    void shouldRegressStagedStrategyWithStageVerdictAndSkippedNodes() {
        CompiledStrategy baseline = stagedStrategy("V1", "PASS", "PASS");
        CompiledStrategy candidate = stagedStrategy("V2", "REJECT", "PASS");
        Map<String, Object> variables = Map.of();
        StrategyExecutionSnapshot baselineSnapshot = regressionService.execute(baseline, variables);
        StrategyRegressionSample sample = StrategyRegressionSample.fromSnapshot("S1", variables, baselineSnapshot);
        StrategyRegressionReport rejected = regressionService.regress(candidate, List.of(sample), BigDecimal.ZERO);
        StrategyRegressionSample candidateSample = StrategyRegressionSample.fromSnapshot("S2", variables,
            regressionService.execute(candidate, variables));
        StrategyRegressionReport consistent = regressionService.regress(candidate, List.of(candidateSample),
            BigDecimal.ZERO);

        assertAll(
            () -> assertEquals(List.of("FRAUD", "CREDIT"), baselineSnapshot.stages().stream()
                .map(StageAssessment::stage).toList()),
            () -> assertEquals("PASS", baselineSnapshot.stages().get(1).verdict()),
            () -> assertTrue(baselineSnapshot.skippedNodeIds().isEmpty()),
            () -> assertFalse(rejected.passed()),
            () -> assertTrue(rejected.differences().getFirst().diffFields().contains("OUTCOME")),
            () -> assertTrue(rejected.differences().getFirst().diffFields().contains("STAGES")),
            () -> assertTrue(rejected.differences().getFirst().diffFields().contains("SKIPPED_NODES")),
            () -> assertEquals(List.of("credit_rule", "credit_verify"),
                rejected.differences().getFirst().actualSkippedNodeIds()),
            () -> assertEquals("SKIPPED", rejected.differences().getFirst().actualStages().get(1).verdict()),
            () -> assertTrue(consistent.passed()),
            () -> assertEquals(0, consistent.differenceCount())
        );
    }

    private CompiledStrategy policyStrategy(String version, String action, String reasonCode, String riskScore,
                                            String suggestAmount, String suggestRate, int suggestTerm) {
        Map<String, Object> condition = Map.of("kind", "COMPARISON", "variableCode", "baseScore",
            "valueType", "DECIMAL", "operator", "GE", "operands", List.of(new BigDecimal("600")));
        Map<String, Object> rule = new java.util.LinkedHashMap<>();
        rule.put("ruleCode", reasonCode);
        rule.put("condition", condition);
        rule.put("action", action);
        rule.put("reasonCode", reasonCode);
        rule.put("riskScore", new BigDecimal(riskScore));
        rule.put("suggestAmount", new BigDecimal(suggestAmount));
        rule.put("suggestRate", new BigDecimal(suggestRate));
        rule.put("suggestTerm", suggestTerm);
        return compiler.compile(new StrategyDefinition("risk", version, "POLICY",
            List.of(new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(rule)))), List.of()));
    }

    private CompiledStrategy stagedStrategy(String version, String fraudAction, String creditAction) {
        Map<String, Object> fraudRule = Map.of("ruleCode", "FRAUD_" + fraudAction, "defaultRow", true,
            "action", fraudAction, "reasonCode", "FRAUD_" + fraudAction);
        Map<String, Object> creditRule = Map.of("ruleCode", "CREDIT_" + creditAction, "defaultRow", true,
            "action", creditAction, "reasonCode", "CREDIT_" + creditAction);
        return compiler.compile(new StrategyDefinition("CREDIT_DEFAULT", version, "fraud_rule",
            List.of(StrategyNode.staged("fraud_rule", "RULE_SET", Map.of("rules", List.of(fraudRule)), "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", Map.of("rules", List.of(creditRule)), "CREDIT"),
                StrategyNode.staged("credit_verify", "RULE_SET",
                    Map.of("rules", List.of(Map.of("ruleCode", "CREDIT_VERIFY", "defaultRow", true,
                        "action", "PASS", "reasonCode", "CREDIT_VERIFY"))), "CREDIT")),
            List.of(StrategyEdge.between("credit_rule", "credit_verify")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS")))));
    }

    private StrategyRegressionSample sample(String id, String amount, CompiledStrategy baseline) {
        Map<String, Object> variables = Map.of("amount", new BigDecimal(amount));
        return new StrategyRegressionSample(id, variables, executor.execute(baseline, variables));
    }

    private CompiledStrategy definition(String version, String threshold) {
        return compiler.compile(new StrategyDefinition("risk", version, "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT"),
                StrategyNode.of("C", "LIMIT")),
            List.of(new StrategyEdge("A", "B", condition(threshold)),
                new StrategyEdge("A", "C", LogicalCondition.of(LogicalOperator.NOT, condition(threshold))))));
    }

    private ComparisonCondition condition(String threshold) {
        return ComparisonCondition.of("amount", ValueType.DECIMAL, ConditionOperator.LT, threshold);
    }
}
