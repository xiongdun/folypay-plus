package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelInvocationCommand;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyArtifactDegradeException;
import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyGuardrailEvaluator;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRuntimeRelease;
import com.folypay.risk.core.strategy.StrategyValidationException;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.IRiskStrategyVersionService;
import com.folypay.risk.service.ModelInvocationService;
import com.folypay.risk.service.impl.RiskStrategyReleaseServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("策略制品、节点超时异常降级与禁止静默通过")
class StrategyDegradeTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyAssessmentEvaluator evaluator = new StrategyAssessmentEvaluator(
        new StrategyDefinitionCodec(jsonMapper), jsonMapper);

    @Test
    @DisplayName("策略制品哈希不匹配按批准人工路径降级并保存降级证据")
    void shouldDegradeArtifactHashMismatchToManualWithEvidence() {
        DecisionContext context = DecisionVersionResolverTest.context();
        context.setVersion(new DecisionVersion("SV1", 1L, "VS1", "OFFLINE-V1", "ENGINE-1", "b".repeat(64)));
        context.setVariables(new LinkedHashMap<>(Map.of("baseScore", new BigDecimal("700"))));
        context.setArtifactDegrade(new StrategyArtifactDegradeException(10L, 1L, 100L, "SV1", 5L, "VS1",
            "ENGINE-1", "b".repeat(64), "MANUAL", "STRATEGY_HASH_MISMATCH", "已冻结策略制品哈希不一致"));
        ReleasedDecisionStrategyExecutor executor = executor();
        executor.execute(context);
        new DecisionArbitrator(new DecisionStateMapper(), jsonMapper).arbitrate(context);

        RiskDecisionNode node = context.getStrategyNodes().getFirst();
        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, context.getAssessment().outcome()),
            () -> assertEquals(List.of("STRATEGY_HASH_MISMATCH"), context.getAssessment().reasonCodes()),
            () -> assertEquals("DEGRADED", node.getNodeStatus()),
            () -> assertEquals("STRATEGY_ARTIFACT", node.getDegradeSource()),
            () -> assertEquals("STRATEGY_HASH_MISMATCH", node.getDegradeCode()),
            () -> assertTrue(node.getImpactScope().contains("MANUAL")),
            () -> assertEquals("STRATEGY_HASH_MISMATCH", context.getDecision().getDegradeCode()),
            () -> assertTrue(context.getDecision().getDegradeDetail().contains("STRATEGY_ARTIFACT")),
            () -> assertTrue(context.getRuleHits().isEmpty())
        );
    }

    @Test
    @DisplayName("策略制品不可用按批准等待数据路径输出等待状态而非通过")
    void shouldDegradeArtifactUnavailableToWaitingData() {
        DecisionContext context = DecisionVersionResolverTest.context();
        context.setVersion(new DecisionVersion("SV1", 1L, "VS1", "OFFLINE-V1", "ENGINE-1", "b".repeat(64)));
        context.setVariables(new LinkedHashMap<>(Map.of("baseScore", new BigDecimal("700"))));
        context.setArtifactDegrade(new StrategyArtifactDegradeException(10L, 1L, 100L, "SV1", 5L, "VS1",
            "ENGINE-1", "b".repeat(64), "WAITING_DATA", "STRATEGY_ARTIFACT_UNAVAILABLE", "策略制品不存在"));
        executor().execute(context);
        new DecisionArbitrator(new DecisionStateMapper(), jsonMapper).arbitrate(context);
        assertEquals(DecisionOutcome.WAITING_DATA, context.getAssessment().outcome());
        assertEquals("PROCESSING".equals(context.getDecision().getProcessStatus())
            || "WAITING_DATA".equals(context.getDecision().getProcessStatus()), true);
        assertEquals(null, context.getDecision().getRiskResult());
    }

    @Test
    @DisplayName("发布路由制品异常按策略级配置抛出降级类型，未配置或FAIL时显式失败")
    void shouldResolveStrategyLevelArtifactDegradePolicy() {
        RiskStrategyReleaseMapper releaseMapper = mock(RiskStrategyReleaseMapper.class);
        RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
        RiskStrategyVersionMapper versionMapper = mock(RiskStrategyVersionMapper.class);
        IRiskStrategyVersionService versionService = mock(IRiskStrategyVersionService.class);
        RiskStrategyReleaseServiceImpl service = new RiskStrategyReleaseServiceImpl(releaseMapper, strategyMapper,
            versionMapper, versionService, new StrategyReleaseSelector(), new StrategyGuardrailEvaluator());
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(1L);
        strategy.setSceneCode("CREDIT");
        strategy.setCurrentReleaseId(10L);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        RiskStrategyRelease release = new RiskStrategyRelease();
        release.setReleaseId(10L);
        release.setStrategyId(1L);
        release.setStrategyVersionId(100L);
        release.setSceneCode("CREDIT");
        release.setReleaseMode("ONLINE");
        release.setReleaseStatus("ACTIVE");
        release.setApprovalStatus("APPROVED");
        release.setEffectiveTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(releaseMapper.selectActiveByStrategyId(1L)).thenReturn(List.of(release));
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(100L);
        version.setStrategyId(1L);
        version.setVersionNo("V1");
        version.setVersionStatus("PUBLISHED");
        version.setVariableSetId(5L);
        version.setVariableSetVersion("VS1");
        version.setEngineVersion("ENGINE-1");
        version.setArtifactHash("b".repeat(64));
        when(versionMapper.selectById(100L)).thenReturn(version);
        when(versionMapper.selectByIds(any())).thenReturn(List.of(version));
        when(versionService.getCompiledStrategy(100L)).thenThrow(new ServiceException("已冻结策略制品哈希不一致: 100"));
        StrategyRouteContext route = new StrategyRouteContext("CREDIT", 10L, "APP", "", "KEY",
            LocalDateTime.of(2026, 12, 26, 12, 0));

        version.setDegradePolicyJson("{\"artifactError\":\"MANUAL\"}");
        StrategyArtifactDegradeException degraded = assertThrows(StrategyArtifactDegradeException.class,
            () -> service.beginDecision(1L, route));
        assertAll(
            () -> assertEquals("MANUAL", degraded.degradePath()),
            () -> assertEquals("STRATEGY_HASH_MISMATCH", degraded.degradeCode()),
            () -> assertEquals(5L, degraded.variableSetId()),
            () -> assertEquals("VS1", degraded.variableSetVersion()),
            () -> assertEquals(10L, degraded.releaseId())
        );

        version.setDegradePolicyJson("");
        ServiceException undeclared = assertThrows(ServiceException.class, () -> service.beginDecision(1L, route));
        assertTrue(undeclared.getMessage().contains("未批准"));
        version.setDegradePolicyJson("{\"degradePath\":\"FAIL\"}");
        assertThrows(ServiceException.class, () -> service.beginDecision(1L, route));
        version.setDegradePolicyJson("{\"degradePath\":\"PASS\"}");
        ServiceException invalid = assertThrows(ServiceException.class, () -> service.beginDecision(1L, route));
        assertTrue(invalid.getMessage().contains("降级配置非法"));
    }

    @Test
    @DisplayName("版本解析捕获已批准制品降级并固定版本元数据")
    void shouldCatchArtifactDegradeInVersionResolver() {
        RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
        RiskStrategyVersionMapper versionMapper = mock(RiskStrategyVersionMapper.class);
        IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(10L);
        strategy.setStrategyCode("risk");
        strategy.setSceneCode("CREDIT");
        when(strategyMapper.selectEnabledByScene("CREDIT")).thenReturn(strategy);
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(100L);
        version.setStrategyId(10L);
        version.setVersionNo("SV1");
        version.setVariableSetId(5L);
        version.setVariableSetVersion("VS1");
        version.setEngineVersion("ENGINE-1");
        version.setArtifactHash("b".repeat(64));
        when(versionMapper.selectById(100L)).thenReturn(version);
        when(releaseService.beginDecision(eq(10L), any())).thenThrow(new StrategyArtifactDegradeException(
            10L, 1L, 100L, "SV1", 5L, "VS1", "ENGINE-1", "b".repeat(64), "MANUAL",
            "STRATEGY_HASH_MISMATCH", "hash mismatch"));
        DecisionContext context = DecisionVersionResolverTest.context();

        DecisionVersion resolved = new DecisionVersionResolver(strategyMapper, versionMapper, releaseService)
            .resolve(context);

        assertAll(
            () -> assertEquals("SV1", resolved.strategyVersion()),
            () -> assertEquals("VS1", resolved.variableSetVersion()),
            () -> assertEquals("ENGINE-1", resolved.engineVersion()),
            () -> assertNotNull(context.getArtifactDegrade()),
            () -> assertEquals("MANUAL", context.getArtifactDegrade().degradePath()),
            () -> assertEquals(5L, context.getDecision().getVariableSetId()),
            () -> assertEquals("REAL", context.getDecision().getExecutionMode()),
            () -> assertEquals(10L, context.getDecision().getStrategyId())
        );
    }

    @Test
    @DisplayName("节点超时按批准人工路径降级并保存超时影响范围")
    void shouldDegradeNodeTimeoutToManual() {
        ModelInvocationService modelService = slowModelService();
        StrategyCompiled compiled = compileModel(Map.of("modelVersionId", 11L, "timeoutMs", 1,
            "degradePath", "MANUAL"));
        DecisionContext real = modelContextWithCompiled(compiled, modelService);
        executor(modelService).execute(real);
        new DecisionArbitrator(new DecisionStateMapper(), jsonMapper).arbitrate(real);

        RiskDecisionNode node = real.getStrategyNodes().getFirst();
        assertAll(
            () -> assertEquals(DecisionOutcome.MANUAL, real.getAssessment().outcome()),
            () -> assertTrue(real.getAssessment().reasonCodes().contains("NODE_TIMEOUT")),
            () -> assertEquals("DEGRADED", node.getNodeStatus()),
            () -> assertEquals("NODE_TIMEOUT", node.getDegradeCode()),
            () -> assertEquals("STRATEGY_NODE", node.getDegradeSource()),
            () -> assertTrue(node.getImpactScope().contains("timeoutMs")),
            () -> assertEquals("NODE_TIMEOUT", real.getDecision().getDegradeCode())
        );
    }

    @Test
    @DisplayName("节点超时未声明降级路径时显式失败，不静默通过")
    void shouldFailExplicitlyWhenNodeTimeoutHasNoApprovedDegrade() {
        ModelInvocationService modelService = slowModelService();
        StrategyCompiled compiled = compileModel(Map.of("modelVersionId", 11L, "timeoutMs", 1));
        DecisionContext context = modelContextWithCompiled(compiled, modelService);

        ServiceException exception = assertThrows(ServiceException.class,
            () -> executor(modelService).execute(context));

        assertAll(
            () -> assertTrue(exception.getMessage().contains("超时")),
            () -> assertTrue(context.getAssessment() == null || context.getAssessment().outcome() != DecisionOutcome.PASS),
            () -> assertEquals("FAIL", context.getStrategyNodes().getFirst().getNodeStatus())
        );
    }

    @Test
    @DisplayName("编译阶段拒绝未批准的节点降级路径")
    void shouldRejectInvalidNodeDegradePathAtCompile() {
        StrategyCompiler compiler = new StrategyCompiler(jsonMapper);
        StrategyDefinition definition = new StrategyDefinition("risk", "V1", "MODEL",
            List.of(new StrategyNode("MODEL", "MODEL", Map.of("modelVersionId", 11L, "degradePath", "ALLOW"))),
            List.of());
        StrategyValidationException exception = assertThrows(StrategyValidationException.class,
            () -> compiler.compile(definition));
        assertTrue(exception.getMessage().contains("降级配置非法"));
    }

    private ReleasedDecisionStrategyExecutor executor() {
        IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
        return new ReleasedDecisionStrategyExecutor(releaseService, mock(IRiskListEntryService.class),
            mock(ModelInvocationService.class), evaluator, jsonMapper);
    }

    private IRiskStrategyReleaseService releaseServiceMock() {
        IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
        when(releaseService.executeDecision(any(), any())).thenAnswer(invocation -> {
            StrategyExecutionSession session = invocation.getArgument(0);
            return session.execute(invocation.getArgument(1));
        });
        return releaseService;
    }

    private ReleasedDecisionStrategyExecutor executor(ModelInvocationService modelService) {
        return new ReleasedDecisionStrategyExecutor(releaseServiceMock(), mock(IRiskListEntryService.class),
            modelService, evaluator, jsonMapper);
    }

    private DecisionContext modelContextWithCompiled(StrategyCompiled compiled, ModelInvocationService modelService) {
        LocalDateTime now = LocalDateTime.of(2026, 12, 26, 12, 0);
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(900L);
        decision.setAttemptNo(1);
        decision.setDecisionTime(now);
        decision.setRequestTime(now.minusMinutes(1));
        DecisionContext context = new DecisionContext(null, decision);
        StrategyRuntimeRelease champion = new StrategyRuntimeRelease(1L, 10L, 100L, "V1",
            compiled.compiled().artifactHash(), "CREDIT", "NEW", "ONLINE", "ACTIVE", "APPROVED", null, "", "",
            BigDecimal.valueOf(100), now.minusDays(1), null, compiled.compiled());
        context.setStrategySession(new StrategyReleaseSelector().select(List.of(champion), 1L,
            new StrategyRouteContext("CREDIT", 10L, "APP", "", "REQ-TIMEOUT", now)));
        context.setVersion(new DecisionVersion("V1", 1L, "VS1", "OFFLINE-V1", "ENGINE-1",
            compiled.compiled().artifactHash()));
        context.setVariables(new LinkedHashMap<>(Map.of("baseScore", new BigDecimal("700"))));
        return context;
    }

    private StrategyCompiled compileModel(Map<String, Object> config) {
        CompiledStrategy compiled = new StrategyCompiler(jsonMapper).compile(new StrategyDefinition("risk", "V1",
            "MODEL", List.of(new StrategyNode("MODEL", "MODEL", config)), List.of()));
        return new StrategyCompiled(compiled);
    }

    private ModelInvocationService slowModelService() {
        ModelInvocationService service = mock(ModelInvocationService.class);
        when(service.execute(any(ModelInvocationCommand.class))).thenAnswer(invocation -> {
            Thread.sleep(30L);
            ModelInvocationCommand command = invocation.getArgument(0);
            ModelMetadata metadata = new ModelMetadata("TIMEOUT_MODEL", "SCORECARD", "MV1", "VS", "VS1",
                "a".repeat(64), true);
            ModelExecutionResult result = new ModelExecutionResult(metadata, new BigDecimal("700"), "LOW",
                List.of("MODEL_OK"), List.of());
            RiskDecisionModel evidence = new RiskDecisionModel();
            evidence.setModelCode("TIMEOUT_MODEL");
            evidence.setModelVersion("MV1");
            evidence.setModelVersionId(command.modelVersionId());
            evidence.setCallSeq(command.callSeq());
            evidence.setArtifactHash("a".repeat(64));
            evidence.setModelStatus("SUCCESS");
            return new ModelInvocationResult(result, evidence);
        });
        return service;
    }

    private record StrategyCompiled(CompiledStrategy compiled) {
    }
}
