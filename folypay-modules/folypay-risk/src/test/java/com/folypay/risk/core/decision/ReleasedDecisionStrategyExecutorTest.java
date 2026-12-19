package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelInvocationCommand;
import com.folypay.risk.core.model.ModelInvocationException;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.strategy.CompiledStrategy;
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
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.RiskListUnavailablePolicy;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.ModelInvocationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("发布策略真实节点在线执行")
class ReleasedDecisionStrategyExecutorTest {

    private final IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
    private final IRiskListEntryService listService = mock(IRiskListEntryService.class);
    private final ModelInvocationService modelService = mock(ModelInvocationService.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ReleasedDecisionStrategyExecutor executor = new ReleasedDecisionStrategyExecutor(releaseService,
        listService, modelService, new StrategyAssessmentEvaluator(new StrategyDefinitionCodec(jsonMapper), jsonMapper),
        jsonMapper);

    @Test
    @DisplayName("真实策略无规则命中时保存空集合并转人工而非默认通过")
    void shouldKeepRealEmptyRuleHitsWithoutDefaultPass() {
        Map<String, Object> rule = rule("baseScore", "GT", 900, "PASS");
        DecisionContext context = context(new StrategyDefinition("10", "SV1", "POLICY",
            List.of(new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(rule)))), List.of()));

        executor.execute(context);

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, context.getAssessment().outcome()),
            () -> assertEquals(List.of("NO_RULE_HIT"), context.getAssessment().reasonCodes()),
            () -> assertTrue(context.getRuleHits().isEmpty()),
            () -> assertEquals(1, context.getStrategyNodes().size())
        );
        verify(releaseService).executeDecision(eq(context.getStrategySession()), eq(context.getVariables()));
    }

    @Test
    @DisplayName("有效黑名单按决策时点命中并保存名单版本和对象哈希")
    void shouldExecuteEffectiveListAtDecisionTime() {
        StrategyNode list = new StrategyNode("BLACK_CHECK", "LIST", Map.of(
            "subjectType", "CUSTOMER", "subjectHashVariable", "listSubjectHash"));
        DecisionContext context = context(new StrategyDefinition("10", "SV1", "BLACK_CHECK", List.of(list), List.of()));
        context.setVariables(new java.util.LinkedHashMap<>(Map.of("listSubjectHash", "hash-customer-1")));
        RiskListEntryVo entry = new RiskListEntryVo();
        entry.setEntryId(88L);
        entry.setListType("BLACK");
        entry.setSubjectType("CUSTOMER");
        entry.setSubjectHash("hash-customer-1");
        entry.setListVersion("LIST-V7");
        entry.setReasonCode("BLACK_HIT");
        entry.setStrategyAction("REJECT");
        entry.setEffectiveTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(listService.matchEffective(eq("CUSTOMER"), eq("hash-customer-1"),
            eq(context.getDecision().getDecisionTime()), eq(RiskListUnavailablePolicy.FAIL_FAST)))
            .thenReturn(RiskListMatchResultVo.available(List.of(entry)));

        executor.execute(context);

        RiskDecisionRuleHit hit = context.getRuleHits().getFirst();
        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, context.getAssessment().outcome()),
            () -> assertEquals(1, context.getRuleHits().size()),
            () -> assertEquals("LIST-V7", hit.getRuleVersion()),
            () -> assertEquals("RISK_LIST_88", hit.getRuleCode()),
            () -> assertTrue(hit.getEvidenceData().contains("hash-customer-1")),
            () -> assertEquals("BLACK_CHECK", context.getRuleHitNodeIds().get(hit))
        );
    }

    @Test
    @DisplayName("名单不可用显式降级转人工且不伪装真实未命中")
    void shouldDegradeUnavailableListWithoutFabricatedMiss() {
        StrategyNode list = new StrategyNode("LIST_CHECK", "LIST", Map.of(
            "subjectHash", "hash-customer-1", "unavailablePolicy", "DEGRADE", "unavailableAction", "MANUAL"));
        DecisionContext context = context(new StrategyDefinition("10", "SV1", "LIST_CHECK", List.of(list), List.of()));
        when(listService.matchEffective(any(), any(), any(), eq(RiskListUnavailablePolicy.DEGRADE)))
            .thenReturn(RiskListMatchResultVo.degraded("list unavailable"));

        executor.execute(context);

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, context.getAssessment().outcome()),
            () -> assertTrue(context.getRuleHits().isEmpty()),
            () -> assertEquals("DEGRADED", context.getStrategyNodes().getFirst().getNodeStatus()),
            () -> assertEquals("RISK_LIST_UNAVAILABLE", context.getStrategyNodes().getFirst().getDegradeCode())
        );
    }

    @Test
    @DisplayName("多个批准模型独立执行并保留各自输入输出和版本")
    void shouldInvokeMultipleModelsIndependently() {
        StrategyNode fraud = new StrategyNode("FRAUD", "MODEL", Map.of("modelVersionId", 11L,
            "scoreTarget", "FRAUD", "inputVariables", List.of("baseScore")));
        StrategyNode application = new StrategyNode("APPLICATION", "MODEL", Map.of("modelVersionId", 22L,
            "scoreTarget", "RISK", "inputVariables", List.of("baseScore")));
        StrategyNode policy = new StrategyNode("POLICY", "RULE_SET", Map.of("rules",
            List.of(rule("baseScore", "GE", 650, "PASS"))));
        DecisionContext context = context(new StrategyDefinition("10", "SV1", "FRAUD",
            List.of(fraud, application, policy), List.of(new StrategyEdge("FRAUD", "APPLICATION", null),
                new StrategyEdge("APPLICATION", "POLICY", null))));
        when(modelService.execute(any(ModelInvocationCommand.class))).thenAnswer(invocation -> {
            ModelInvocationCommand command = invocation.getArgument(0);
            boolean fraudModel = command.modelVersionId().equals(11L);
            return invocation(fraudModel ? "FRAUD_MODEL" : "APPLICATION_MODEL",
                fraudModel ? "MV1" : "MV2", fraudModel ? new BigDecimal("120") : new BigDecimal("720"),
                command.callSeq(), "SUCCESS");
        });

        executor.execute(context);
        ArgumentCaptor<ModelInvocationCommand> commands = ArgumentCaptor.forClass(ModelInvocationCommand.class);
        verify(modelService, org.mockito.Mockito.times(2)).execute(commands.capture());

        assertAll(
            () -> assertEquals(DecisionOutcome.PASS, context.getAssessment().outcome()),
            () -> assertEquals(0, new BigDecimal("120").compareTo(context.getAssessment().fraudScore())),
            () -> assertEquals(0, new BigDecimal("720").compareTo(context.getAssessment().riskScore())),
            () -> assertEquals(List.of(1, 2), commands.getAllValues().stream().map(ModelInvocationCommand::callSeq).toList()),
            () -> assertEquals(List.of(11L, 22L),
                commands.getAllValues().stream().map(ModelInvocationCommand::modelVersionId).toList()),
            () -> assertEquals(List.of("FRAUD_MODEL", "APPLICATION_MODEL"),
                context.getModelResults().stream().map(RiskDecisionModel::getModelCode).toList()),
            () -> assertEquals(2, context.getModelResults().size())
        );
    }

    @Test
    @DisplayName("模型失败证据保持FAIL并按节点批准路径转人工")
    void shouldKeepFailedModelEvidenceWhenDegraded() {
        StrategyNode model = new StrategyNode("MODEL", "MODEL", Map.of(
            "modelVersionId", 11L, "onFailure", "MANUAL", "timeoutMs", 20));
        DecisionContext context = context(new StrategyDefinition("10", "SV1", "MODEL", List.of(model), List.of()));
        RiskDecisionModel failed = evidence("TIMEOUT_MODEL", "MV1", 1, "FAIL");
        when(modelService.execute(any())).thenThrow(new ServiceException("model timeout",
            new ModelInvocationException("model timeout", new TimeoutException("timeout"), failed)));

        executor.execute(context);

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, context.getAssessment().outcome()),
            () -> assertEquals(1, context.getModelResults().size()),
            () -> assertEquals("FAIL", context.getModelResults().getFirst().getModelStatus()),
            () -> assertEquals("DEGRADED", context.getStrategyNodes().getFirst().getNodeStatus()),
            () -> assertEquals("MODEL_INVOCATION_FAILED", context.getStrategyNodes().getFirst().getDegradeCode())
        );
    }

    private DecisionContext context(StrategyDefinition definition) {
        DecisionContext context = DecisionVersionResolverTest.context();
        CompiledStrategy compiled = new StrategyCompiler().compile(definition);
        StrategyRuntimeRelease champion = new StrategyRuntimeRelease(1L, 10L, 100L, "SV1",
            compiled.artifactHash(), "CREDIT", "NEW", "ONLINE", "ACTIVE", "APPROVED", null, "", "",
            new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 0, 0), null, compiled);
        StrategyExecutionSession session = new StrategyReleaseSelector().select(List.of(champion), 1L,
            new StrategyRouteContext("CREDIT", 3001L, "APP", "", "REQ-RELEASE",
                context.getDecision().getDecisionTime()));
        context.setStrategySession(session);
        context.setVersion(new DecisionVersion("SV1", 1L, "VS1", "OFFLINE-V1", "ENGINE-1",
            compiled.artifactHash()));
        context.setVariables(new java.util.LinkedHashMap<>(Map.of("baseScore", new BigDecimal("800"))));
        when(releaseService.executeDecision(any(), any())).thenAnswer(invocation -> {
            StrategyExecutionSession fixed = invocation.getArgument(0);
            return fixed.execute(invocation.getArgument(1));
        });
        return context;
    }

    private Map<String, Object> rule(String variable, String operator, int operand, String action) {
        return Map.of("ruleCode", "POLICY_RULE", "condition", Map.of("kind", "COMPARISON",
            "variableCode", variable, "valueType", "DECIMAL", "operator", operator,
            "operands", List.of(new BigDecimal(String.valueOf(operand)))),
            "action", action, "reasonCode", "POLICY_RULE");
    }

    private ModelInvocationResult invocation(String code, String version, BigDecimal score, int callSeq, String status) {
        ModelMetadata metadata = new ModelMetadata(code, "SCORECARD", version, "VS", "VS1", "a".repeat(64), true);
        ModelExecutionResult result = new ModelExecutionResult(metadata, score, "LOW", List.of(code + "_OK"), List.of());
        return new ModelInvocationResult(result, evidence(code, version, callSeq, status));
    }

    private RiskDecisionModel evidence(String code, String version, int callSeq, String status) {
        RiskDecisionModel evidence = new RiskDecisionModel();
        evidence.setModelCode(code);
        evidence.setModelVersion(version);
        evidence.setModelVersionId((long) callSeq);
        evidence.setCallSeq(callSeq);
        evidence.setArtifactHash("a".repeat(64));
        evidence.setModelStatus(status);
        return evidence;
    }
}
