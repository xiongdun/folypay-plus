package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelInvocationCommand;
import com.folypay.risk.core.model.ModelInvocationException;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.ScorecardModelExecutor;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.FraudScorecardCatalog;
import com.folypay.risk.core.strategy.FraudScriptCatalog;
import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRuntimeRelease;
import com.folypay.risk.core.variable.ContextVariableResolver;
import com.folypay.risk.core.variable.ExternalVariableResolver;
import com.folypay.risk.core.variable.FraudVariableCatalog;
import com.folypay.risk.core.variable.OfflineVariableRepository;
import com.folypay.risk.core.variable.OfflineVariableResolver;
import com.folypay.risk.core.variable.ResolvedVariable;
import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableResolutionEngine;
import com.folypay.risk.core.variable.VariableResolutionResult;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.ModelInvocationService;
import com.folypay.risk.service.RelationVariableCodes;
import com.folypay.risk.service.RiskListVariableCodes;
import com.folypay.risk.support.DecisionTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("反欺诈信号接入策略、名单、模型并输出独立 fraudScore")
class FraudDecisionIntegrationTest {

    private static final Long MODEL_VERSION_ID = 501L;
    private static final String SUBJECT_HASH = EncryptUtils.encryptBySha256("2001");

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyCompiler compiler = new StrategyCompiler(jsonMapper);
    private final StrategyDefinitionCodec codec = new StrategyDefinitionCodec(jsonMapper);
    private final StrategyAssessmentEvaluator evaluator =
        new StrategyAssessmentEvaluator(codec, jsonMapper);
    private final IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
    private final IRiskListEntryService listService = mock(IRiskListEntryService.class);
    private final ModelInvocationService modelService = mock(ModelInvocationService.class);
    private final ReleasedDecisionStrategyExecutor executor = new ReleasedDecisionStrategyExecutor(
        releaseService, listService, modelService, evaluator, jsonMapper);
    private final ScorecardModelExecutor scorecardExecutor = new ScorecardModelExecutor(jsonMapper);

    @BeforeEach
    void setUp() {
        when(listService.matchEffective(any(), any(), any(), any()))
            .thenReturn(RiskListMatchResultVo.available(List.of()));
        when(releaseService.executeDecision(any(), any())).thenAnswer(invocation -> {
            StrategyExecutionSession fixed = invocation.getArgument(0);
            return fixed.execute(invocation.getArgument(1));
        });
        when(modelService.execute(any())).thenAnswer(invocation -> invokeScorecard(invocation.getArgument(0)));
    }

    @Test
    @DisplayName("反欺诈变量集覆盖剧本、名单与设备信号并接入名单和评分卡模型策略")
    void shouldCoverFraudVariablesAndCompileStrategyWithListAndModel() {
        StrategyDefinition definition = FraudScriptCatalog.strategyDefinition(
            FraudScriptCatalog.STRATEGY_CODE, FraudScriptCatalog.STRATEGY_VERSION, MODEL_VERSION_ID);
        CompiledStrategy compiled = compiler.compile(definition);
        CompiledStrategy restored = compiler.compile(codec.parse(codec.toJson(definition)));
        Set<String> signalCodes = FraudScriptCatalog.signals().stream()
            .map(FraudScriptCatalog.FraudSignal::code).collect(Collectors.toSet());
        Set<String> variableCodes = FraudVariableCatalog.variableCodes().stream().collect(Collectors.toSet());
        Map<String, Object> scorecard = jsonMapper.readValue(FraudScorecardCatalog.scorecardJson(),
            new TypeReference<>() {
            });
        List<Map<String, Object>> scorecardVariables = castList(scorecard.get("variables"));
        List<String> scorecardCodes = scorecardVariables.stream()
            .map(item -> String.valueOf(item.get("code"))).toList();

        assertAll(
            () -> assertTrue(variableCodes.containsAll(signalCodes)),
            () -> assertTrue(variableCodes.containsAll(FraudScriptCatalog.referencedVariables())),
            () -> assertTrue(variableCodes.containsAll(RiskListVariableCodes.ALL)),
            () -> assertEquals(9, compiled.nodes().size()),
            () -> assertEquals(FraudScriptCatalog.LIST_NODE_ID, compiled.entryNodeId()),
            () -> assertEquals(FraudScriptCatalog.MODEL_NODE_ID,
                compiled.topologicalOrder().get(compiled.topologicalOrder().size() - 2)),
            () -> assertEquals(FraudScriptCatalog.VERDICT_NODE_ID,
                compiled.topologicalOrder().getLast()),
            () -> assertEquals(compiled.artifactHash(), restored.artifactHash()),
            () -> assertEquals(FraudScorecardCatalog.MODEL_INPUT_VARIABLES, scorecardCodes),
            () -> assertTrue(FraudVariableCatalog.definitions().stream()
                .allMatch(item -> "CONTINUE".equals(item.missingPolicy()) && "N".equals(item.requiredFlag()))),
            () -> assertTrue(FraudVariableCatalog.relationCodes().containsAll(RelationVariableCodes.ALL)),
            () -> assertEquals("OFFLINE", FraudVariableCatalog.definition("listScore").sourceType()),
            () -> assertEquals("EXTERNAL", FraudVariableCatalog.definition("device_risk_score").sourceType()),
            () -> assertEquals("CONTEXT", FraudVariableCatalog.definition("kyc_provider").sourceType())
        );
        assertTrue(FraudScriptCatalog.conditionVariables().stream().allMatch(code -> {
            String dataType = FraudVariableCatalog.definition(code).dataType();
            return "NUMBER".equals(dataType) || "BOOLEAN".equals(dataType) || "STRING".equals(dataType);
        }));
        assertTrue(compiled.nodes().stream().anyMatch(node -> "LIST".equals(node.nodeType())
            && FraudScriptCatalog.LIST_NODE_ID.equals(node.nodeId())));
        assertTrue(compiled.nodes().stream().anyMatch(node -> "MODEL".equals(node.nodeType())
            && "FRAUD".equals(node.configuration().get("scoreTarget"))
            && MODEL_VERSION_ID.equals(node.configuration().get("modelVersionId"))));
    }

    @Test
    @DisplayName("上下文、离线关系/名单与外部设备变量经统一变量解析后进入反欺诈决策")
    void shouldResolveFraudVariablesFromContextOfflineAndExternalBeforeDecision() {
        Map<String, Object> contextSnapshot = normalContextVariables();
        Instant decisionTime = Instant.parse("2026-12-26T02:00:00Z");
        Map<String, VariableSnapshot> snapshots = new LinkedHashMap<>();
        contextSnapshot.forEach((code, value) ->
            snapshots.put(code, VariableSnapshot.present(value, decisionTime, decisionTime)));
        VariableResolutionContext resolutionContext = new VariableResolutionContext(decisionTime,
            "CUSTOMER:" + SUBJECT_HASH, "OFFLINE-FRAUD-V1", snapshots);
        OfflineVariableRepository offlineRepository = (code, version, subjectKey, dataVersion) ->
            relationOrListSnapshot(code, decisionTime);
        ExternalVariableResolver externalResolver = new ExternalVariableResolver((definition, context) ->
            FraudScriptCatalog.SIGNAL_DEVICE_RISK_SCORE.equals(definition.variableCode())
                ? VariableSnapshot.present(new BigDecimal("85"), decisionTime, decisionTime)
                : VariableSnapshot.missing(MissingReason.NOT_COLLECTED));
        VariableResolutionEngine engine = new VariableResolutionEngine(List.of(
            new ContextVariableResolver(),
            new OfflineVariableResolver(offlineRepository),
            externalResolver));
        VariableResolutionResult resolved = engine.resolve(fraudDefinitions(), resolutionContext);
        Map<String, Object> variables = new LinkedHashMap<>();
        resolved.executionOrder().forEach(code -> variables.put(code, resolved.values().get(code).value()));

        DecisionContext context = context(variables);
        executor.execute(context);

        assertAll(
            () -> assertEquals(0, new BigDecimal("4").compareTo(
                (BigDecimal) resolved.values().get(RelationVariableCodes.DENSE_SUBGRAPH_SIZE).value())),
            () -> assertEquals(0, new BigDecimal("30").compareTo(
                (BigDecimal) resolved.values().get("listScore").value())),
            () -> assertEquals(0, new BigDecimal("85").compareTo(
                (BigDecimal) resolved.values().get(FraudScriptCatalog.SIGNAL_DEVICE_RISK_SCORE).value())),
            () -> assertEquals("KYNECT", variables.get(FraudScriptCatalog.SIGNAL_KYC_PROVIDER)),
            () -> assertEquals(DecisionOutcome.REJECT, context.getAssessment().outcome()),
            () -> assertTrue(context.getAssessment().reasonCodes().contains("FRAUD_GANG_CORE")),
            () -> assertNotNull(context.getAssessment().fraudScore()),
            () -> assertNull(context.getAssessment().riskScore()),
            () -> assertTrue(context.getRuleHits().stream().anyMatch(hit ->
                "FRAUD_GANG_CORE".equals(hit.getRuleCode()) && "Y".equals(hit.getHitFlag())))
        );
    }

    @Test
    @DisplayName("KYC、行为与设备信号命中剧本，高信用分不自动通过与正常犹豫不误伤")
    void shouldHitKycBehaviorAndDeviceSignalsWithoutAutoPass() {
        Map<String, Object> mismatch = normalVariables();
        mismatch.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG, true);
        mismatch.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FIELDS, "NAME,DOCUMENT");
        mismatch.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_SOURCES, "OCR,CUSTOMER_PROFILE");
        DecisionContext mismatchContext = assess(mismatch);

        Map<String, Object> biometricBoundary = normalVariables();
        biometricBoundary.put(FraudScriptCatalog.SIGNAL_FACE_VERIFICATION_BOUNDARY, true);
        DecisionContext boundaryContext = assess(biometricBoundary);

        Map<String, Object> deviceRisk = normalVariables();
        deviceRisk.put(FraudScriptCatalog.SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG, true);
        deviceRisk.put(FraudScriptCatalog.SIGNAL_DEVICE_ROOTED_FLAG, true);
        deviceRisk.put(FraudScriptCatalog.SIGNAL_DEVICE_EMULATOR_FLAG, true);
        DecisionContext deviceContext = assess(deviceRisk);

        Map<String, Object> fastFill = normalVariables();
        fastFill.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("30"));
        fastFill.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("1"));
        fastFill.put(FraudScriptCatalog.SIGNAL_COPY_PASTE_COUNT, new BigDecimal("2"));
        DecisionContext fastContext = assess(fastFill);

        Map<String, Object> hesitation = normalVariables();
        hesitation.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("300"));
        hesitation.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("12"));
        DecisionContext hesitationContext = assess(hesitation);

        RiskDecisionRuleHit mismatchHit = hit(mismatchContext, "FRAUD_IDENTITY_MISMATCH");
        RiskDecisionRuleHit deviceHit = hit(deviceContext, "FRAUD_IDENTITY_DEVICE_ENVIRONMENT");
        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, mismatchContext.getAssessment().outcome()),
            () -> assertEquals("NAME,DOCUMENT",
                evidenceValues(mismatchHit).get(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FIELDS)),
            () -> assertEquals("OCR,CUSTOMER_PROFILE",
                evidenceValues(mismatchHit).get(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_SOURCES)),
            () -> assertEquals(DecisionOutcome.MANUAL, boundaryContext.getAssessment().outcome()),
            () -> assertTrue(boundaryContext.getAssessment().reasonCodes().contains(
                "FRAUD_IDENTITY_BIOMETRIC_BOUNDARY")),
            () -> assertEquals(DecisionOutcome.MANUAL, deviceContext.getAssessment().outcome()),
            () -> assertTrue(deviceContext.getAssessment().reasonCodes().contains(
                "FRAUD_IDENTITY_DEVICE_ENVIRONMENT")),
            () -> assertEquals(Boolean.TRUE,
                evidenceValues(deviceHit).get(FraudScriptCatalog.SIGNAL_DEVICE_ROOTED_FLAG)),
            () -> assertEquals(DecisionOutcome.MANUAL, fastContext.getAssessment().outcome()),
            () -> assertTrue(fastContext.getAssessment().reasonCodes().contains("FRAUD_AGENCY_FAST_STANDARD")),
            () -> assertEquals(DecisionOutcome.PASS, hesitationContext.getAssessment().outcome()),
            () -> assertTrue(hesitationContext.getAssessment().reasonCodes().contains(
                FraudScriptCatalog.NO_HIT_REASON_CODE)),
            () -> assertFalse(hesitationContext.getAssessment().reasonCodes().stream()
                .anyMatch(code -> code.startsWith("FRAUD_AGENCY"))),
            () -> assertNull(mismatchContext.getAssessment().riskScore()),
            () -> assertNull(fastContext.getAssessment().riskScore())
        );
    }

    @Test
    @DisplayName("团伙核心与边缘节点分层处置，高信用分命中团伙仍拒绝且 fraudScore 独立输出")
    void shouldRejectGangCoreWithHighCreditScoreAndOutputIndependentFraudScore() {
        Map<String, Object> core = normalVariables();
        core.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, new BigDecimal("4"));
        core.put(RelationVariableCodes.SHARED_NODE_COUNT, new BigDecimal("2"));
        core.put(RelationVariableCodes.RELATED_FRAUD_RATE, new BigDecimal("0.50"));
        core.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "DEVICE,CONTACT");
        DecisionContext coreContext = assess(core);
        new DecisionArbitrator(new DecisionStateMapper(), jsonMapper).arbitrate(coreContext);

        Map<String, Object> edge = normalVariables();
        edge.put(RelationVariableCodes.SHARED_NODE_COUNT, new BigDecimal("1"));
        edge.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, new BigDecimal("3"));
        edge.put(RelationVariableCodes.RELATED_FRAUD_RATE, BigDecimal.ZERO);
        edge.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "DEVICE");
        DecisionContext edgeContext = assess(edge);

        RiskDecision decision = coreContext.getDecision();
        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, coreContext.getAssessment().outcome()),
            () -> assertEquals(DecisionOutcome.MANUAL, edgeContext.getAssessment().outcome()),
            () -> assertTrue(coreContext.getAssessment().reasonCodes().contains("FRAUD_GANG_CORE")),
            () -> assertEquals(FinalFlag.Y.getCode(), hit(coreContext, "FRAUD_GANG_CORE").getHardStopFlag()),
            () -> assertTrue(edgeContext.getAssessment().reasonCodes().contains("FRAUD_GANG_EDGE_STEP_UP")),
            () -> assertFalse(edgeContext.getAssessment().reasonCodes().contains("FRAUD_GANG_CORE")),
            () -> assertNotNull(decision.getFraudScore()),
            () -> assertNull(decision.getRiskScore()),
            () -> assertEquals(0, coreContext.getAssessment().fraudScore().compareTo(decision.getFraudScore())),
            () -> assertEquals("REJECT", decision.getRiskResult()),
            () -> assertEquals("Y", decision.getFinalFlag()),
            () -> assertNotNull(coreContext.getModelResults().stream()
                .filter(model -> "SUCCESS".equals(model.getModelStatus())).findFirst().orElse(null))
        );
    }

    @Test
    @DisplayName("欺诈名单命中按层级处置，名单不可用时降级转人工且不伪报未命中")
    void shouldApplyFraudListAndDegradeWhenListUnavailable() {
        RiskListEntryVo blackEntry = listEntry("BLACK", "REJECT", "FRAUD_LIST_BLACK");
        when(listService.matchEffective(eq("CUSTOMER"), eq(SUBJECT_HASH), any(), any()))
            .thenReturn(RiskListMatchResultVo.available(List.of(blackEntry)));
        DecisionContext blackContext = assess(normalVariables());

        RiskListEntryVo grayEntry = listEntry("GRAY", "MANUAL", "FRAUD_LIST_GRAY");
        when(listService.matchEffective(eq("CUSTOMER"), eq(SUBJECT_HASH), any(), any()))
            .thenReturn(RiskListMatchResultVo.available(List.of(grayEntry)));
        DecisionContext grayContext = assess(normalVariables());

        when(listService.matchEffective(eq("CUSTOMER"), eq(SUBJECT_HASH), any(), any()))
            .thenReturn(RiskListMatchResultVo.degraded("fraud list unavailable"));
        DecisionContext degradedContext = assess(normalVariables());

        RiskDecisionRuleHit blackHit = hit(blackContext, "RISK_LIST_88");
        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, blackContext.getAssessment().outcome()),
            () -> assertEquals(FraudScriptCatalog.LIST_NODE_ID,
                blackContext.getRuleHitNodeIds().get(blackHit)),
            () -> assertEquals("LIST-V7", blackHit.getRuleVersion()),
            () -> assertEquals(DecisionOutcome.MANUAL, grayContext.getAssessment().outcome()),
            () -> assertTrue(grayContext.getAssessment().reasonCodes().contains("FRAUD_LIST_GRAY")),
            () -> assertEquals(DecisionOutcome.MANUAL, degradedContext.getAssessment().outcome()),
            () -> assertTrue(degradedContext.getAssessment().reasonCodes().contains("RISK_LIST_UNAVAILABLE")),
            () -> assertEquals("DEGRADED", degradedContext.getStrategyNodes().stream()
                .filter(node -> FraudScriptCatalog.LIST_NODE_ID.equals(node.getNodeId()))
                .findFirst().orElseThrow().getNodeStatus()),
            () -> assertTrue(degradedContext.getRuleHits().stream()
                .noneMatch(hit -> hit.getRuleCode().startsWith("RISK_LIST_")))
        );
    }

    @Test
    @DisplayName("反欺诈决策场景与决策域可经请求校验进入统一主链")
    void shouldAcceptFraudDecisionScene() {
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-FRAUD-VALIDATE");
        request.setSceneCode(FraudScriptCatalog.SCENE_CODE);
        request.setDecisionDomain(FraudScriptCatalog.DECISION_DOMAIN);
        new DecisionRequestValidator().validate(request);
        assertEquals(FraudScriptCatalog.SCENE_CODE, request.getSceneCode());
        assertEquals(FraudScriptCatalog.DECISION_DOMAIN, request.getDecisionDomain());
    }

    @Test
    @DisplayName("高 fraudScore 模型阈值转人工且模型失败按批准路径降级不通过")
    void shouldGateHighFraudScoreAndDegradeModelFailure() {
        Map<String, Object> highScore = normalVariables();
        highScore.put(FraudScriptCatalog.SIGNAL_FACE_MATCH_SCORE, new BigDecimal("60"));
        highScore.put(FraudScriptCatalog.SIGNAL_LIVENESS_SCORE, new BigDecimal("60"));
        highScore.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("30"));
        highScore.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("3"));
        highScore.put(FraudScriptCatalog.SIGNAL_COPY_PASTE_COUNT, new BigDecimal("1"));
        highScore.put(FraudScriptCatalog.SIGNAL_DEVICE_RISK_SCORE, new BigDecimal("90"));
        highScore.put("listScore", new BigDecimal("60"));
        DecisionContext highContext = assess(highScore);

        RiskDecisionModel failedEvidence = new RiskDecisionModel();
        failedEvidence.setModelCode(FraudScorecardCatalog.MODEL_CODE);
        failedEvidence.setModelVersion(FraudScorecardCatalog.MODEL_VERSION);
        failedEvidence.setModelVersionId(MODEL_VERSION_ID);
        failedEvidence.setCallSeq(1);
        failedEvidence.setArtifactHash(EncryptUtils.encryptBySha256(FraudScorecardCatalog.scorecardJson()));
        failedEvidence.setModelStatus("FAIL");
        doThrow(new ServiceException("fraud model failure",
            new ModelInvocationException("fraud model failure", new RuntimeException("timeout"), failedEvidence)))
            .when(modelService).execute(any());
        DecisionContext failedContext = assess(normalVariables());
        Set<String> scriptRuleCodes = FraudScriptCatalog.scripts().stream()
            .flatMap(script -> script.rules().stream())
            .map(FraudScriptCatalog.FraudRuleTemplate::ruleCode)
            .collect(Collectors.toSet());

        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, highContext.getAssessment().outcome()),
            () -> assertTrue(highContext.getAssessment().fraudScore()
                .compareTo(FraudScorecardCatalog.HIGH_SCORE_THRESHOLD) >= 0),
            () -> assertTrue(highContext.getAssessment().reasonCodes().contains(
                FraudScriptCatalog.FRAUD_SCORE_HIGH_REASON_CODE)),
            () -> assertFalse(highContext.getRuleHits().stream()
                .anyMatch(hit -> "Y".equals(hit.getHitFlag())
                    && scriptRuleCodes.contains(hit.getRuleCode()))),
            () -> assertEquals(DecisionOutcome.MANUAL, failedContext.getAssessment().outcome()),
            () -> assertTrue(failedContext.getAssessment().reasonCodes().contains("MODEL_INVOCATION_FAILED")),
            () -> assertEquals("DEGRADED", failedContext.getStrategyNodes().stream()
                .filter(node -> FraudScriptCatalog.MODEL_NODE_ID.equals(node.getNodeId()))
                .findFirst().orElseThrow().getNodeStatus()),
            () -> assertEquals("FAIL", failedContext.getModelResults().getFirst().getModelStatus()),
            () -> assertNull(failedContext.getAssessment().fraudScore())
        );
    }

    private DecisionContext assess(Map<String, Object> variables) {
        DecisionContext context = context(variables);
        executor.execute(context);
        return context;
    }

    private DecisionContext context(Map<String, Object> variables) {
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-FRAUD-" + System.nanoTime());
        request.setSceneCode(FraudScriptCatalog.SCENE_CODE);
        request.setDecisionDomain(FraudScriptCatalog.DECISION_DOMAIN);
        request.getContextSnapshot().put("bureau_score", new BigDecimal("780"));
        request.getContextSnapshot().put("baseScore", new BigDecimal("800"));
        request.getContextSnapshot().put("monthlyIncome", new BigDecimal("50000"));
        request.getContextSnapshot().put("monthlyDebt", BigDecimal.ZERO);
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(900L);
        decision.setSceneCode(FraudScriptCatalog.SCENE_CODE);
        decision.setDecisionDomain(FraudScriptCatalog.DECISION_DOMAIN);
        decision.setRequestId(request.getRequestId());
        decision.setCustomerId(request.getCustomerId());
        decision.setProductId(request.getProductId());
        decision.setChannel(request.getChannelCode());
        decision.setCustomerGroup("");
        decision.setDecisionTime(request.getOccurredAt());
        decision.setRequestTime(LocalDateTime.of(2026, 12, 15, 11, 59));
        decision.setAttemptNo(1);
        DecisionContext context = new DecisionContext(request, decision);
        CompiledStrategy compiled = compiler.compile(FraudScriptCatalog.strategyDefinition(
            FraudScriptCatalog.STRATEGY_CODE, FraudScriptCatalog.STRATEGY_VERSION, MODEL_VERSION_ID));
        StrategyRuntimeRelease champion = new StrategyRuntimeRelease(1L, 10L, 100L,
            FraudScriptCatalog.STRATEGY_VERSION, compiled.artifactHash(), FraudScriptCatalog.SCENE_CODE, "NEW",
            "ONLINE", "ACTIVE", "APPROVED", null, "", "", new BigDecimal("100"),
            LocalDateTime.of(2026, 1, 1, 0, 0), null, compiled);
        StrategyExecutionSession session = new StrategyReleaseSelector().select(List.of(champion), 1L,
            new StrategyRouteContext(FraudScriptCatalog.SCENE_CODE, 3001L, "APP", "",
                request.getRequestId(), decision.getDecisionTime()));
        context.setStrategySession(session);
        context.setVersion(new DecisionVersion(FraudScriptCatalog.STRATEGY_VERSION, 1L,
            FraudVariableCatalog.VARIABLE_SET_VERSION, "OFFLINE-FRAUD-V1", FraudScriptCatalog.ENGINE_VERSION,
            compiled.artifactHash()));
        context.setVariables(new LinkedHashMap<>(variables));
        return context;
    }

    private ModelInvocationResult invokeScorecard(ModelInvocationCommand command) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        command.inputs().forEach((key, value) -> inputs.put(key, value));
        ModelMetadata metadata = new ModelMetadata(FraudScorecardCatalog.MODEL_CODE, "SCORECARD",
            FraudScorecardCatalog.MODEL_VERSION, FraudVariableCatalog.VARIABLE_SET_CODE,
            FraudVariableCatalog.VARIABLE_SET_VERSION,
            EncryptUtils.encryptBySha256(FraudScorecardCatalog.scorecardJson()), true);
        ModelExecutionResult result = scorecardExecutor.execute(
            new ModelExecutionRequest(metadata, FraudScorecardCatalog.scorecardJson(), inputs));
        RiskDecisionModel evidence = new RiskDecisionModel();
        evidence.setModelCode(FraudScorecardCatalog.MODEL_CODE);
        evidence.setModelVersion(FraudScorecardCatalog.MODEL_VERSION);
        evidence.setModelVersionId(command.modelVersionId());
        evidence.setCallSeq(command.callSeq());
        evidence.setArtifactHash(metadata.artifactHash());
        evidence.setModelStatus("SUCCESS");
        evidence.setScore(result.score());
        evidence.setRiskLevel(result.grade());
        return new ModelInvocationResult(result, evidence);
    }

    private VariableSnapshot relationOrListSnapshot(String code, Instant decisionTime) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(RelationVariableCodes.FIRST_DEGREE_COUNT, new BigDecimal("1"));
        values.put(RelationVariableCodes.SECOND_DEGREE_COUNT, BigDecimal.ZERO);
        values.put(RelationVariableCodes.SHARED_NODE_COUNT, BigDecimal.ZERO);
        values.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, new BigDecimal("4"));
        values.put(RelationVariableCodes.RELATED_OVERDUE_RATE, BigDecimal.ZERO);
        values.put(RelationVariableCodes.RELATED_FRAUD_RATE, new BigDecimal("0.50"));
        values.put("listScore", new BigDecimal("30"));
        values.put("listLevel", "C");
        values.put("listTier1HitCount", BigDecimal.ZERO);
        values.put("listTier2HitCount", BigDecimal.ONE);
        values.put("listTier3HitCount", BigDecimal.ZERO);
        values.put("listRecentHitDays", new BigDecimal("5"));
        values.put("listMaxSeverity", "MEDIUM");
        Object value = values.get(code);
        return value == null ? VariableSnapshot.missing(MissingReason.NOT_COLLECTED)
            : VariableSnapshot.present(value, decisionTime, decisionTime);
    }

    private List<VariableDefinition> fraudDefinitions() {
        List<VariableDefinition> definitions = new ArrayList<>();
        for (FraudVariableCatalog.FraudVariableDefinition definition : FraudVariableCatalog.definitions()) {
            definitions.add(new VariableDefinition(definition.variableCode(), definition.dataType(),
                VariableSource.valueOf(definition.sourceType()), definition.sourceCode(),
                FraudVariableCatalog.INITIAL_VERSION, List.of(), null, null, sourceField(definition.calcLogic())));
        }
        return definitions;
    }

    private String sourceField(String calcLogic) {
        if (StringUtils.isBlank(calcLogic) || "{}".equals(calcLogic)) {
            return null;
        }
        Map<String, Object> logic = jsonMapper.readValue(calcLogic, new TypeReference<>() {
        });
        Object sourceField = logic.get("sourceField");
        return sourceField == null ? null : sourceField.toString();
    }

    private Map<String, Object> normalContextVariables() {
        Map<String, Object> variables = normalVariables();
        variables.remove(RelationVariableCodes.FIRST_DEGREE_COUNT);
        variables.remove(RelationVariableCodes.SECOND_DEGREE_COUNT);
        variables.remove(RelationVariableCodes.SHARED_NODE_COUNT);
        variables.remove(RelationVariableCodes.DENSE_SUBGRAPH_SIZE);
        variables.remove(RelationVariableCodes.RELATED_OVERDUE_RATE);
        variables.remove(RelationVariableCodes.RELATED_FRAUD_RATE);
        variables.remove("listScore");
        variables.remove("listLevel");
        variables.remove("listTier1HitCount");
        variables.remove("listTier2HitCount");
        variables.remove("listTier3HitCount");
        variables.remove("listRecentHitDays");
        variables.remove("listMaxSeverity");
        variables.remove(FraudScriptCatalog.SIGNAL_DEVICE_RISK_SCORE);
        return variables;
    }

    private Map<String, Object> normalVariables() {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_FACE_VERIFICATION_FAILED, false);
        variables.put(FraudScriptCatalog.SIGNAL_FACE_VERIFICATION_BOUNDARY, false);
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_SOURCES, "OCR,CUSTOMER_PROFILE");
        variables.put(FraudScriptCatalog.SIGNAL_KYC_PROVIDER, "KYNECT");
        variables.put(FraudScriptCatalog.SIGNAL_KYC_THRESHOLD_VERSION, "KYNECT-THRESHOLD-V1");
        variables.put(FraudScriptCatalog.SIGNAL_FACE_MATCH_SCORE, new BigDecimal("92"));
        variables.put(FraudScriptCatalog.SIGNAL_LIVENESS_SCORE, new BigDecimal("95"));
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYMENT_INFO_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_INCOME_PROOF_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYMENT_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_INCOME_PROOF_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_CONTACT_REUSE_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_CONTACT_REUSE_WINDOW_DAYS, new BigDecimal("30"));
        variables.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("240"));
        variables.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("5"));
        variables.put(FraudScriptCatalog.SIGNAL_COPY_PASTE_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_BATCH_SUBMIT_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_ROOTED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_EMULATOR_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_PROXY_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_TAMPERED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_HOOK_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_SENSOR_CONSISTENT_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_RISK_SCORE, new BigDecimal("5"));
        variables.put(RelationVariableCodes.FIRST_DEGREE_COUNT, new BigDecimal("1"));
        variables.put(RelationVariableCodes.SECOND_DEGREE_COUNT, BigDecimal.ZERO);
        variables.put(RelationVariableCodes.SHARED_NODE_COUNT, BigDecimal.ZERO);
        variables.put(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, BigDecimal.ONE);
        variables.put(RelationVariableCodes.RELATED_OVERDUE_RATE, BigDecimal.ZERO);
        variables.put(RelationVariableCodes.RELATED_FRAUD_RATE, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_SHARED_APPLY_COUNT_24H, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_RECENT_OVERDUE_COUNT_30D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_NEW_CUSTOMER_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_FIRST_LOAN_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_APPLY_TO_LIMIT_RATIO, new BigDecimal("0.60"));
        variables.put(FraudScriptCatalog.SIGNAL_MULTI_CHANNEL_APPLY_24H, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_INSIDER_CONFIRMED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_OFF_HOURS_OPERATION_COUNT_7D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_CUSTOMER_CONCENTRATION_RATIO, new BigDecimal("0.20"));
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_REF_HASH, "employee-hash-001");
        variables.put(FraudScriptCatalog.SIGNAL_STORE_REF_HASH, "store-hash-001");
        variables.put("listScore", new BigDecimal("5"));
        variables.put("listLevel", "E");
        variables.put("listTier1HitCount", BigDecimal.ZERO);
        variables.put("listTier2HitCount", BigDecimal.ZERO);
        variables.put("listTier3HitCount", BigDecimal.ZERO);
        variables.put("listRecentHitDays", BigDecimal.ZERO);
        variables.put("listMaxSeverity", "LOW");
        return variables;
    }

    private RiskListEntryVo listEntry(String listType, String strategyAction, String reasonCode) {
        RiskListEntryVo entry = new RiskListEntryVo();
        entry.setEntryId(88L);
        entry.setListType(listType);
        entry.setSubjectType("CUSTOMER");
        entry.setSubjectHash(SUBJECT_HASH);
        entry.setListVersion("LIST-V7");
        entry.setReasonCode(reasonCode);
        entry.setStrategyAction(strategyAction);
        entry.setEffectiveTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        return entry;
    }

    private RiskDecisionRuleHit hit(DecisionContext context, String ruleCode) {
        return context.getRuleHits().stream()
            .filter(item -> ruleCode.equals(item.getRuleCode())
                && FinalFlag.Y.getCode().equals(item.getHitFlag()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("未命中规则: " + ruleCode));
    }

    private Map<String, Object> evidenceValues(RiskDecisionRuleHit hit) {
        Map<String, Object> evidence = jsonMapper.readValue(hit.getEvidenceData(), new TypeReference<>() {
        });
        Object values = evidence.get("evidenceValues");
        if (!(values instanceof Map<?, ?> map)) {
            throw new AssertionError("规则证据缺少 evidenceValues: " + hit.getRuleCode());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, value) -> result.put(String.valueOf(key), value));
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castList(Object value) {
        return value instanceof List<?> list
            ? list.stream().map(item -> (Map<String, Object>) item).toList() : List.of();
    }
}
