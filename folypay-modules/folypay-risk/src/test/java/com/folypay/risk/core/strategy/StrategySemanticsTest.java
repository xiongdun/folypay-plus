package com.folypay.risk.core.strategy;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.core.decision.DecisionArbitrator;
import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionOutcome;
import com.folypay.risk.core.decision.DecisionResponseMapper;
import com.folypay.risk.core.decision.DecisionStateMapper;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.ReleasedDecisionStrategyExecutor;
import com.folypay.risk.core.decision.RiskAssessment;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.RiskListUnavailablePolicy;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.ModelInvocationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("策略优先级、决策表、决策树、子策略与分层处置")
class StrategySemanticsTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyAssessmentEvaluator evaluator = new StrategyAssessmentEvaluator(
        new StrategyDefinitionCodec(jsonMapper), jsonMapper);
    private final DecisionVersion version = new DecisionVersion("SV1", 1L, "VS1", "OFFLINE-V1",
        "ENGINE-1", "a".repeat(64));

    @Test
    @DisplayName("规则按显式优先级执行，低优先级通过不会覆盖拒绝且记录两条命中")
    void shouldExecuteByPriorityAndKeepRejectConclusion() {
        StrategyNode node = new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(
            rule("LOW_PASS", 1, "PASS", Map.of("priority", 1)),
            rule("HIGH_REJECT", 1, "REJECT", Map.of("priority", 100)))));
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        Map<String, Object> variables = Map.of("baseScore", new BigDecimal("800"));

        List<RiskDecisionRuleHit> hits = evaluator.evaluateRules(node, variables, version, builder);
        RiskAssessment assessment = evaluator.complete(builder);

        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, assessment.outcome()),
            () -> assertEquals(2, hits.size()),
            () -> assertEquals("HIGH_REJECT", hits.getFirst().getRuleCode()),
            () -> assertEquals("LOW_PASS", hits.get(1).getRuleCode()),
            () -> assertTrue(hits.stream().allMatch(hit -> "Y".equals(hit.getHitFlag()))),
            () -> assertEquals(List.of("HIGH_REJECT", "LOW_PASS"), assessment.reasonCodes())
        );
    }

    @Test
    @DisplayName("互斥组仅执行首条命中，其余规则记录互斥跳过原因")
    void shouldSkipLaterMutexRulesWithReason() {
        StrategyNode node = new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(
            rule("FIRST", 1, "MANUAL", Map.of("mutexGroup", "DEVICE", "priority", 20)),
            rule("SECOND", 1, "REJECT", Map.of("mutexGroup", "DEVICE", "priority", 10)))));
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();

        List<RiskDecisionRuleHit> hits = evaluator.evaluateRules(node, Map.of("baseScore", new BigDecimal("800")),
            version, builder);
        RiskAssessment assessment = evaluator.complete(builder);

        RiskDecisionRuleHit skipped = hits.get(1);
        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, assessment.outcome()),
            () -> assertEquals(2, hits.size()),
            () -> assertEquals("FIRST", hits.getFirst().getRuleCode()),
            () -> assertEquals("SECOND", skipped.getRuleCode()),
            () -> assertEquals("N", skipped.getHitFlag()),
            () -> assertEquals("SKIPPED", skipped.getHitResult()),
            () -> assertEquals(StrategyAssessmentEvaluator.SKIP_MUTEX_GROUP, skipped.getReasonCode()),
            () -> assertTrue(skipped.getEvidenceData().contains("FIRST")),
            () -> assertEquals("DEVICE", skipped.getMutexGroup())
        );
    }

    @Test
    @DisplayName("硬限制命中后停止后续可覆盖规则且低严重度动作不能覆盖拒绝")
    void shouldLockHardStopAndRecordSkippedEvidence() {
        StrategyNode node = new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(
            rule("HARD_REJECT", 1, "REJECT", Map.of("priority", 50, "hardStopFlag", "Y")),
            rule("LATER_PASS", 1, "PASS", Map.of("priority", 1)))));
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        List<RiskDecisionRuleHit> hits = evaluator.evaluateRules(node, Map.of("baseScore", new BigDecimal("800")),
            version, builder);
        RiskAssessment assessment = evaluator.complete(builder);

        RiskDecisionRuleHit skipped = hits.get(1);
        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, assessment.outcome()),
            () -> assertEquals(2, hits.size()),
            () -> assertEquals("N", skipped.getHitFlag()),
            () -> assertEquals(StrategyAssessmentEvaluator.SKIP_HARD_STOP, skipped.getReasonCode()),
            () -> assertTrue(skipped.getEvidenceData().contains("HARD_REJECT"))
        );
    }

    @Test
    @DisplayName("命中即停规则后续规则记录停止证据，模型低严重度动作不能覆盖硬限制")
    void shouldStopOnHitAndKeepHardStopOverModelAction() {
        StrategyNode node = new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(
            rule("STOP_RULE", 1, "MANUAL", Map.of("priority", 10, "stopOnHit", "Y")),
            rule("NEVER", 1, "PASS", Map.of("priority", 1)))));
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        List<RiskDecisionRuleHit> hits = evaluator.evaluateRules(node, Map.of("baseScore", new BigDecimal("800")),
            version, builder);
        evaluator.applyListEntries(new StrategyNode("LIST", "LIST", Map.of()), List.of(), version, builder);

        assertAll(
            () -> assertEquals(2, hits.size()),
            () -> assertEquals("N", hits.get(1).getHitFlag()),
            () -> assertEquals(StrategyAssessmentEvaluator.SKIP_STOP_ON_HIT, hits.get(1).getReasonCode()),
            () -> assertEquals(DecisionOutcome.MANUAL, evaluator.complete(builder).outcome())
        );
    }

    @Test
    @DisplayName("决策表按优先级矩阵执行、支持通配列并记录命中行与输入值")
    void shouldEvaluateDecisionTableMatrixWithWildcardAndDefaultRow() {
        StrategyNode table = new StrategyNode("TABLE", "DECISION_TABLE", decisionTable());
        StrategyAssessmentEvaluator.AssessmentBuilder first = evaluator.builder();
        List<RiskDecisionRuleHit> firstHits = evaluator.evaluateRules(table,
            Map.of("baseScore", new BigDecimal("800"), "channel", "APP"), version, first);
        RiskAssessment firstResult = evaluator.complete(first);

        StrategyAssessmentEvaluator.AssessmentBuilder second = evaluator.builder();
        List<RiskDecisionRuleHit> secondHits = evaluator.evaluateRules(table,
            Map.of("baseScore", new BigDecimal("650"), "channel", "APP"), version, second);
        RiskAssessment secondResult = evaluator.complete(second);

        StrategyAssessmentEvaluator.AssessmentBuilder fallback = evaluator.builder();
        List<RiskDecisionRuleHit> fallbackHits = evaluator.evaluateRules(table,
            Map.of("baseScore", new BigDecimal("500"), "channel", "APP"), version, fallback);
        RiskAssessment fallbackResult = evaluator.complete(fallback);

        RiskDecisionRuleHit firstHit = firstHits.getFirst();
        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, firstResult.outcome()),
            () -> assertEquals("APPROVE", firstResult.reasonCodes().getFirst()),
            () -> assertEquals(0, new BigDecimal("10000").compareTo(firstResult.suggestAmount())),
            () -> assertEquals(12, firstResult.suggestion().getTerm()),
            () -> assertTrue(firstHit.getEvidenceData().contains("\"rowNo\":1")),
            () -> assertTrue(firstHit.getEvidenceData().contains("800")),
            () -> assertEquals(DecisionOutcome.MANUAL, secondResult.outcome()),
            () -> assertEquals(1, secondHits.size()),
            () -> assertEquals(DecisionOutcome.REJECT, fallbackResult.outcome()),
            () -> assertTrue(fallbackResult.reasonCodes().contains("DEFAULT_REJECT")),
            () -> assertTrue(fallbackHits.getFirst().getEvidenceData().contains("\"defaultHit\":true"))
        );
    }

    @Test
    @DisplayName("决策树沿唯一分支到叶子并保存分支路径与输入值")
    void shouldEvaluateDecisionTreePath() {
        StrategyNode tree = new StrategyNode("TREE", "DECISION_TREE", treeConfig());
        StrategyAssessmentEvaluator.AssessmentBuilder highBuilder = evaluator.builder();
        List<RiskDecisionRuleHit> highHits = evaluator.evaluateDecisionTree(tree,
            Map.of("baseScore", new BigDecimal("750"), "fraudScore", BigDecimal.ZERO), version, highBuilder);
        RiskAssessment high = evaluator.complete(highBuilder);

        StrategyAssessmentEvaluator.AssessmentBuilder fraudBuilder = evaluator.builder();
        List<RiskDecisionRuleHit> fraudHits = evaluator.evaluateDecisionTree(tree,
            Map.of("baseScore", new BigDecimal("500"), "fraudScore", new BigDecimal("700")), version, fraudBuilder);
        RiskAssessment fraud = evaluator.complete(fraudBuilder);

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, high.outcome()),
            () -> assertEquals(0, new BigDecimal("5000").compareTo(high.suggestAmount())),
            () -> assertEquals(6, high.suggestion().getTerm()),
            () -> assertTrue(highHits.getFirst().getEvidenceData().contains("ROOT")),
            () -> assertTrue(highHits.getFirst().getEvidenceData().contains("HIGH")),
            () -> assertEquals(DecisionOutcome.REJECT, fraud.outcome()),
            () -> assertTrue(fraudHits.getFirst().getEvidenceData().contains("CHECK")),
            () -> assertTrue(fraudHits.getFirst().getEvidenceData().contains("FRAUD_REJECT"))
        );
    }

    @Test
    @DisplayName("子策略固定内联版本执行嵌套节点并保留嵌套路径")
    void shouldExecuteFixedSubStrategyWithNestedEvidence() {
        Map<String, Object> subDefinition = Map.of(
            "strategyId", "SUB",
            "version", "V1",
            "entryNodeId", "SUB_POLICY",
            "nodes", List.of(Map.of("nodeId", "SUB_POLICY", "nodeType", "RULE_SET", "configuration",
                Map.of("rules", List.of(rule("SUB_REJECT", 1, "REJECT", Map.of("reasonCode", "SUB_LIMIT")))))),
            "edges", List.of());
        Map<String, Object> rootDefinition = Map.of(
            "strategyId", "ROOT",
            "version", "V1",
            "entryNodeId", "SUB",
            "nodes", List.of(Map.of("nodeId", "SUB", "nodeType", "SUB_STRATEGY",
                "configuration", Map.of("strategyVersionId", 99L, "definition", subDefinition))),
            "edges", List.of());
        StrategyDefinition definition = new StrategyDefinition("ROOT", "V1", "SUB",
            List.of(new StrategyNode("SUB", "SUB_STRATEGY", Map.of("strategyVersionId", 99L,
                "definition", subDefinition))), List.of());
        CompiledStrategy compiled = new StrategyCompiler(jsonMapper).compile(definition);
        DecisionContext context = execute(compiled, Map.of("baseScore", new BigDecimal("800")));

        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, context.getAssessment().outcome()),
            () -> assertEquals(2, context.getStrategyNodes().size()),
            () -> assertEquals("SUB", context.getStrategyNodes().get(0).getNodeId()),
            () -> assertEquals("SUB/SUB_POLICY", context.getStrategyNodes().get(1).getNodeId()),
            () -> assertTrue(context.getStrategyNodes().get(0).getOutputSummary().contains("\"version\":\"V1\"")),
            () -> assertTrue(context.getRuleHitNodeIds().values().stream().anyMatch("SUB/SUB_POLICY"::equals))
        );
    }

    @Test
    @DisplayName("外部固定版本子策略编译快照不随之后的版本切换发生变化")
    void shouldFixExternalSubStrategyVersionAtCompileTime() {
        Map<String, Object> v1 = Map.of("strategyId", "SUB", "version", "V1", "entryNodeId", "P",
            "nodes", List.of(Map.of("nodeId", "P", "nodeType", "RULE_SET", "configuration",
                Map.of("rules", List.of(rule("SUB_V1", 1, "PASS", Map.of("reasonCode", "SUB_V1")))))),
            "edges", List.of());
        Map<String, Object> v2 = Map.of("strategyId", "SUB", "version", "V2", "entryNodeId", "P",
            "nodes", List.of(Map.of("nodeId", "P", "nodeType", "RULE_SET", "configuration",
                Map.of("rules", List.of(rule("SUB_V2", 1, "REJECT", Map.of("reasonCode", "SUB_V2")))))),
            "edges", List.of());
        StrategyDefinitionCodec codec = new StrategyDefinitionCodec(jsonMapper);
        Map<Long, StrategyDefinition> published = new LinkedHashMap<>();
        published.put(101L, codec.parse(jsonMapper.writeValueAsString(v1)));
        StrategyDefinition root = new StrategyDefinition("ROOT", "V1", "SUB",
            List.of(new StrategyNode("SUB", "SUB_STRATEGY", Map.of("strategyVersionId", 101L))), List.of());
        CompiledStrategy compiled = new StrategyCompiler(jsonMapper).compile(root, node ->
            new ResolvedSubStrategy("SUB:V1", published.get(101L)), StrategyCompiler.DEFAULT_MAX_SUB_STRATEGY_DEPTH);
        String fixedHash = compiled.subStrategy("SUB").artifactHash();
        published.put(101L, codec.parse(jsonMapper.writeValueAsString(v2)));

        DecisionContext context = execute(compiled, Map.of("baseScore", new BigDecimal("800")));

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, context.getAssessment().outcome()),
            () -> assertEquals("SUB_V1", context.getRuleHits().getFirst().getRuleCode()),
            () -> assertEquals(fixedHash, compiled.subStrategy("SUB").artifactHash()),
            () -> assertEquals("V1", compiled.subStrategy("SUB").version())
        );
    }

    @Test
    @DisplayName("子策略循环引用与超过最大嵌套深度在编译期被拒绝")
    void shouldRejectSubStrategyCycleAndDepthOverflow() {
        Map<String, Object> alpha = definitionMap("A", "V1", "A_SUB", null);
        Map<String, Object> beta = definitionMap("B", "V1", "B_SUB", alpha);
        DefinitionContent alphaContent = new DefinitionContent("A", "V1", "A_SUB",
            Map.of("strategyId", "B", "version", "V1", "entryNodeId", "B_SUB",
                "nodes", List.of(Map.of("nodeId", "B_SUB", "nodeType", "SUB_STRATEGY", "configuration",
                    Map.of("definition", beta))), "edges", List.of()));
        Map<String, Object> cycleDefinition = Map.of(
            "strategyId", "A", "version", "V1", "entryNodeId", "A_SUB",
            "nodes", List.of(Map.of("nodeId", "A_SUB", "nodeType", "SUB_STRATEGY", "configuration",
                Map.of("definition", Map.of("strategyId", "B", "version", "V1", "entryNodeId", "B_SUB",
                    "nodes", List.of(Map.of("nodeId", "B_SUB", "nodeType", "SUB_STRATEGY", "configuration",
                        Map.of("definition", Map.of("strategyId", "A", "version", "V1", "entryNodeId", "A_SUB",
                            "nodes", List.of(Map.of("nodeId", "A_SUB", "nodeType", "RULE_SET",
                                "configuration", Map.of()))), "edges", List.of()))),
                    "edges", List.of())))),
            "edges", List.of());
        StrategyCompiler compiler = new StrategyCompiler(jsonMapper);
        StrategyValidationException cycle = assertThrows(StrategyValidationException.class,
            () -> compiler.compile(new StrategyDefinitionCodec(jsonMapper).parse(
                jsonMapper.writeValueAsString(cycleDefinition))));
        assertTrue(cycle.getMessage().contains("循环依赖"));

        Map<String, Object> deep = Map.of("strategyId", "LEAF", "version", "V1", "entryNodeId", "L",
            "nodes", List.of(Map.of("nodeId", "L", "nodeType", "RULE_SET", "configuration", Map.of())),
            "edges", List.of());
        for (int i = 1; i <= 7; i++) {
            deep = Map.of("strategyId", "S" + i, "version", "V1", "entryNodeId", "N",
                "nodes", List.of(Map.of("nodeId", "N", "nodeType", "SUB_STRATEGY",
                    "configuration", Map.of("definition", deep))), "edges", List.of());
        }
        Map<String, Object> finalDeep = deep;
        StrategyValidationException overflow = assertThrows(StrategyValidationException.class,
            () -> compiler.compile(new StrategyDefinitionCodec(jsonMapper).parse(
                jsonMapper.writeValueAsString(finalDeep))));
        assertTrue(overflow.getMessage().contains("最大嵌套深度"));
    }

    @Test
    @DisplayName("分层处置组合输出且硬限制优先于严重度与建议值")
    void shouldCombineDispositionsAndSuggestions() {
        List<Object> dispositions = List.of(
            Map.of("code", "REDUCE_LIMIT", "priority", 2, "parameters", Map.of("amount", 8000)),
            Map.of("code", "SHORTEN_TERM", "priority", 1, "parameters", Map.of("term", 6)));
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("ruleCode", "PASS_ADJUST");
        rule.put("condition", condition("baseScore", "GE", 600));
        rule.put("action", "PASS");
        rule.put("reasonCode", "PASS_ADJUSTED");
        rule.put("dispositions", dispositions);
        rule.put("suggestion", Map.of("amount", 8000, "term", 6, "rate", new BigDecimal("0.18"),
            "downPaymentRate", new BigDecimal("0.10"), "earliestDisburseTime", "2026-12-27T09:00:00"));
        StrategyNode node = new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(rule)));
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        evaluator.evaluateRules(node, Map.of("baseScore", new BigDecimal("700")), version, builder);
        RiskAssessment assessment = evaluator.complete(builder);

        RemoteRiskSuggestion suggestion = assessment.suggestion();
        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, assessment.outcome()),
            () -> assertEquals(2, assessment.dispositions().size()),
            () -> assertEquals("SHORTEN_TERM", assessment.dispositions().getFirst().getCode()),
            () -> assertEquals("REDUCE_LIMIT", assessment.dispositions().get(1).getCode()),
            () -> assertEquals(0, new BigDecimal("8000").compareTo(suggestion.getAmount())),
            () -> assertEquals(6, suggestion.getTerm()),
            () -> assertEquals(0, new BigDecimal("0.18").compareTo(suggestion.getRate())),
            () -> assertEquals(0, new BigDecimal("0.10").compareTo(suggestion.getDownPaymentRate())),
            () -> assertEquals(LocalDateTime.of(2026, 12, 27, 9, 0), suggestion.getEarliestDisburseTime())
        );
    }

    @Test
    @DisplayName("延迟放款与进入催收输出独立处置且不误判为拒绝")
    void shouldOutputDelayAndCollectionDispositions() {
        Map<String, Object> delayRule = new LinkedHashMap<>();
        delayRule.put("ruleCode", "DELAY_ONLY");
        delayRule.put("condition", condition("baseScore", "GE", 600));
        delayRule.put("action", "PASS");
        delayRule.put("dispositions", List.of(Map.of("code", "DELAY", "delayDays", 3,
            "parameters", Map.of("delayDays", 3))));
        delayRule.put("suggestion", Map.of("earliestDisburseTime", "2026-12-30T10:00:00"));
        StrategyAssessmentEvaluator.AssessmentBuilder delayBuilder = evaluator.builder();
        evaluator.evaluateRules(new StrategyNode("P", "RULE_SET", Map.of("rules", List.of(delayRule))),
            Map.of("baseScore", new BigDecimal("700")), version, delayBuilder);
        RiskAssessment delay = evaluator.complete(delayBuilder);

        Map<String, Object> dunningRule = new LinkedHashMap<>();
        dunningRule.put("ruleCode", "COLLECTION");
        dunningRule.put("condition", condition("baseScore", "GE", 600));
        dunningRule.put("action", "MANUAL");
        dunningRule.put("dispositions", List.of(Map.of("code", "DUNNING", "target", "COLLECTION",
            "parameters", Map.of("collectionChannel", "PHONE"))));
        StrategyAssessmentEvaluator.AssessmentBuilder dunningBuilder = evaluator.builder();
        evaluator.evaluateRules(new StrategyNode("P", "RULE_SET", Map.of("rules", List.of(dunningRule))),
            Map.of("baseScore", new BigDecimal("700")), version, dunningBuilder);
        RiskAssessment dunning = evaluator.complete(dunningBuilder);

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, delay.outcome()),
            () -> assertEquals("DELAY", delay.dispositions().getFirst().getCode()),
            () -> assertEquals(LocalDateTime.of(2026, 12, 30, 10, 0), delay.suggestion().getEarliestDisburseTime()),
            () -> assertEquals(DecisionOutcome.MANUAL, dunning.outcome()),
            () -> assertEquals("DUNNING", dunning.dispositions().getFirst().getCode()),
            () -> assertEquals("COLLECTION", dunning.dispositions().getFirst().getTarget())
        );
    }

    @Test
    @DisplayName("仲裁与响应映射保存处置、建议值和关联原决策")
    void shouldMapDispositionsAndSuggestionToDecisionAndRemoteResponse() {
        RiskAssessment assessment = new RiskAssessment(DecisionOutcome.PASS, new BigDecimal("720"),
            new BigDecimal("20"), "LOW", new BigDecimal("8000.00"), new BigDecimal("0.18"),
            List.of("PASS_ADJUSTED"), List.of(disposition("REDUCE_LIMIT", 1)), suggestion());
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(100L);
        decision.setRequestId("REQ-1");
        decision.setAttemptNo(1);
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setOriginalDecisionId(88L);
        request.setDecisionDomain("CREDIT");
        DecisionContext context = new DecisionContext(request, decision);
        context.setVersion(version);
        context.setAssessment(assessment);

        new DecisionArbitrator(new DecisionStateMapper(), jsonMapper).arbitrate(context);
        var remote = new DecisionResponseMapper(jsonMapper).toRemote(decision);

        assertAll(
            () -> assertEquals("CREDIT", decision.getDecisionDomain()),
            () -> assertEquals(88L, decision.getOriginalDecisionId()),
            () -> assertEquals(6, decision.getSuggestTerm()),
            () -> assertTrue(decision.getDispositionJson().contains("REDUCE_LIMIT")),
            () -> assertEquals(88L, remote.getOriginalDecisionId()),
            () -> assertEquals(1, remote.getDispositions().size()),
            () -> assertEquals("REDUCE_LIMIT", remote.getDispositions().getFirst().getCode()),
            () -> assertEquals(6, remote.getSuggestion().getTerm()),
            () -> assertEquals(0, new BigDecimal("8000").compareTo(remote.getSuggestion().getAmount())),
            () -> assertEquals("CREDIT", remote.getExtensions().get("decisionDomain"))
        );
    }

    private DecisionContext execute(CompiledStrategy compiled, Map<String, Object> variables) {
        DecisionContext context = new DecisionContext(null, new RiskDecision());
        context.getDecision().setDecisionId(1L);
        context.getDecision().setAttemptNo(1);
        context.getDecision().setDecisionTime(LocalDateTime.of(2026, 12, 26, 12, 0));
        StrategyRuntimeRelease champion = new StrategyRuntimeRelease(1L, 10L, 100L, compiled.version(),
            compiled.artifactHash(), "CREDIT", "NEW", "ONLINE", "ACTIVE", "APPROVED", null, "", "",
            new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 0, 0), null, compiled);
        StrategyExecutionSession session = new StrategyReleaseSelector().select(List.of(champion), 1L,
            new StrategyRouteContext("CREDIT", 3001L, "APP", "", "REQ-1", context.getDecision().getDecisionTime()));
        context.setStrategySession(session);
        context.setVersion(new DecisionVersion(compiled.version(), 100L, "VS1", "OFFLINE-V1", "ENGINE-1",
            compiled.artifactHash()));
        context.setVariables(new LinkedHashMap<>(variables));
        IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
        IRiskListEntryService listService = mock(IRiskListEntryService.class);
        ModelInvocationService modelService = mock(ModelInvocationService.class);
        when(releaseService.executeDecision(any(), any())).thenAnswer(invocation -> {
            StrategyExecutionSession fixed = invocation.getArgument(0);
            return fixed.execute(invocation.getArgument(1));
        });
        when(listService.matchEffective(any(), any(), any(), any(RiskListUnavailablePolicy.class)))
            .thenReturn(RiskListMatchResultVo.available(List.of()));
        new ReleasedDecisionStrategyExecutor(releaseService, listService, modelService, evaluator, jsonMapper)
            .execute(context);
        return context;
    }

    private Map<String, Object> decisionTable() {
        Map<String, Object> configuration = new LinkedHashMap<>();
        configuration.put("columns", List.of(
            Map.of("code", "score", "variableCode", "baseScore", "operator", "GE", "valueType", "DECIMAL"),
            Map.of("code", "channel", "variableCode", "channel", "operator", "EQ", "valueType", "STRING")));
        configuration.put("rows", List.of(
            Map.of("rowNo", 1, "priority", 10, "cells", Map.of(
                "score", Map.of("value", 700), "channel", Map.of("value", "*")),
                "action", "PASS", "reasonCode", "APPROVE", "suggestAmount", 10000, "riskScore", 720,
                "suggestTerm", 12),
            Map.of("rowNo", 2, "priority", 5, "cells", Map.of(
                "score", Map.of("value", 600), "channel", Map.of("value", "APP", "operator", "EQ")),
                "action", "MANUAL", "reasonCode", "REVIEW"),
            Map.of("rowNo", 3, "defaultRow", true, "action", "REJECT", "reasonCode", "DEFAULT_REJECT")));
        return configuration;
    }

    private Map<String, Object> treeConfig() {
        Map<String, Object> high = new LinkedHashMap<>();
        high.put("nodeId", "HIGH");
        high.put("action", "PASS");
        high.put("reasonCode", "TREE_PASS");
        high.put("suggestAmount", 5000);
        high.put("suggestTerm", 6);
        Map<String, Object> reject = Map.of("nodeId", "FRAUD_REJECT", "action", "REJECT",
            "reasonCode", "TREE_FRAUD_REJECT");
        Map<String, Object> manual = Map.of("nodeId", "LOW_MANUAL", "action", "MANUAL",
            "reasonCode", "TREE_MANUAL");
        Map<String, Object> check = new LinkedHashMap<>();
        check.put("nodeId", "CHECK");
        check.put("variableCode", "fraudScore");
        check.put("operator", "GE");
        check.put("valueType", "DECIMAL");
        check.put("operands", List.of(600));
        check.put("trueNode", reject);
        check.put("falseNode", manual);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("nodeId", "ROOT");
        root.put("variableCode", "baseScore");
        root.put("operator", "GE");
        root.put("valueType", "DECIMAL");
        root.put("operands", List.of(700));
        root.put("trueNode", high);
        root.put("falseNode", check);
        return Map.of("root", root);
    }

    private Map<String, Object> rule(String code, int actionThreshold, String action, Map<String, Object> extra) {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("ruleCode", code);
        rule.put("condition", condition("baseScore", "GE", actionThreshold));
        rule.put("action", action);
        rule.put("reasonCode", code);
        rule.putAll(extra);
        return rule;
    }

    private Map<String, Object> condition(String variable, String operator, int operand) {
        return Map.of("kind", "COMPARISON", "variableCode", variable, "valueType", "DECIMAL",
            "operator", operator, "operands", List.of(new BigDecimal(String.valueOf(operand))));
    }

    private Map<String, Object> definitionMap(String id, String version, String nodeId, Map<String, Object> sub) {
        return Map.of("strategyId", id, "version", version, "entryNodeId", nodeId, "nodes",
            List.of(Map.of("nodeId", nodeId, "nodeType", "RULE_SET", "configuration", Map.of())), "edges", List.of());
    }

    private RemoteRiskDisposition disposition(String code, int priority) {
        RemoteRiskDisposition disposition = new RemoteRiskDisposition();
        disposition.setCode(code);
        disposition.setTarget("LOAN");
        disposition.setPriority(priority);
        return disposition;
    }

    private RemoteRiskSuggestion suggestion() {
        RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
        suggestion.setAmount(new BigDecimal("8000.00"));
        suggestion.setTerm(6);
        suggestion.setRate(new BigDecimal("0.18"));
        suggestion.setDownPaymentRate(new BigDecimal("0.10"));
        suggestion.setEarliestDisburseTime(LocalDateTime.of(2026, 12, 30, 10, 0));
        return suggestion;
    }

    private record DefinitionContent(String strategyId, String version, String nodeId, Map<String, Object> definition) {
    }
}
