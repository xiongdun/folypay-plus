package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionOutcome;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.ReleasedDecisionStrategyExecutor;
import com.folypay.risk.core.model.ModelExecutionResult;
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
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.support.DecisionTestFixture;
import com.folypay.risk.support.InMemoryRiskDecisionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("阶段门控等待数据使用同一决策与固定版本恢复")
class StagedWaitingDataRecoveryTest {

    @Test
    @DisplayName("反欺诈模型等待数据时跳过授信阶段，数据恢复后在同一决策重试并最终通过")
    void shouldRecoverStagedWaitingDataOnSameDecision() {
        JsonMapper jsonMapper = JsonMapper.builder().build();
        StrategyCompiler compiler = new StrategyCompiler(jsonMapper);
        StrategyAssessmentEvaluator evaluator =
            new StrategyAssessmentEvaluator(new StrategyDefinitionCodec(jsonMapper), jsonMapper);
        CompiledStrategy compiled = compiler.compile(stagedDefinition());
        IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
        IRiskListEntryService listService = mock(IRiskListEntryService.class);
        ModelInvocationService modelService = mock(ModelInvocationService.class);
        when(listService.matchEffective(any(), any(), any(), any()))
            .thenReturn(RiskListMatchResultVo.available(List.of()));
        when(releaseService.executeDecision(any(), any())).thenAnswer(invocation -> {
            StrategyExecutionSession fixed = invocation.getArgument(0);
            return fixed.execute(invocation.getArgument(1));
        });
        AtomicInteger fraudModelCalls = new AtomicInteger();
        when(modelService.execute(any())).thenAnswer(invocation -> {
            Long modelVersionId = ((com.folypay.risk.core.model.ModelInvocationCommand) invocation.getArgument(0))
                .modelVersionId();
            if (Long.valueOf(601L).equals(modelVersionId) && fraudModelCalls.incrementAndGet() == 1) {
                RiskDecisionModel evidence = new RiskDecisionModel();
                evidence.setModelCode("FRAUD_SCORE");
                evidence.setModelVersion("V1");
                evidence.setModelVersionId(601L);
                evidence.setCallSeq(1);
                evidence.setArtifactHash("b".repeat(64));
                evidence.setModelStatus("FAIL");
                throw new ServiceException("fraud model temporary unavailable",
                    new ModelInvocationException("fraud model temporary unavailable",
                        new RuntimeException("timeout"), evidence));
            }
            ModelMetadata metadata = new ModelMetadata(Long.valueOf(601L).equals(modelVersionId)
                ? "FRAUD_SCORE" : "A_CARD", "SCORECARD", "V1", "VS1", "VS2", "a".repeat(64), true);
            ModelExecutionResult result = new ModelExecutionResult(metadata,
                Long.valueOf(601L).equals(modelVersionId) ? new BigDecimal("120") : new BigDecimal("680"),
                "B", List.of("SCORED"), List.of());
            RiskDecisionModel evidence = new RiskDecisionModel();
            evidence.setModelCode(metadata.modelCode());
            evidence.setModelVersion("V1");
            evidence.setModelVersionId(modelVersionId);
            evidence.setCallSeq(1);
            evidence.setArtifactHash(metadata.artifactHash());
            evidence.setModelStatus("SUCCESS");
            return new ModelInvocationResult(result, evidence);
        });
        ReleasedDecisionStrategyExecutor strategyExecutor = new ReleasedDecisionStrategyExecutor(
            releaseService, listService, modelService, evaluator, jsonMapper);

        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        AtomicInteger attempts = new AtomicInteger();
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-STAGED-WAIT");
        request.getContextSnapshot().put("fraudReject", BigDecimal.ZERO);
        request.getContextSnapshot().put("creditReject", BigDecimal.ZERO);
        DecisionApplicationService application = fixture.applicationService(context -> {
            int attempt = attempts.incrementAndGet();
            fixture.init.execute(context);
            fixture.validate.execute(context);
            fixture.version.execute(context);
            fixture.variables.execute(context);
            StrategyRuntimeRelease champion = new StrategyRuntimeRelease(1L, 10L, 100L, compiled.version(),
                compiled.artifactHash(), "CREDIT", "NEW", "ONLINE", "ACTIVE", "APPROVED", null, "", "",
                new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 0, 0), null, compiled);
            context.setStrategySession(new StrategyReleaseSelector().select(List.of(champion), 1L,
                new StrategyRouteContext("CREDIT", 3001L, "APP", "", request.getRequestId(),
                    context.getDecision().getDecisionTime())));
            context.setVersion(new DecisionVersion(compiled.version(), 100L, "VS1", "OFFLINE-V1", "ENGINE-1",
                compiled.artifactHash()));
            strategyExecutor.execute(context);
            fixture.arbitrate.execute(context);
            fixture.evidence.execute(context);
        });

        RemoteRiskDecisionVo waiting = application.evaluate(request);
        RemoteRiskDecisionVo waitingSnapshot = application.getDecision("CREDIT", "REQ-STAGED-WAIT");
        RemoteRiskDecisionVo recovered = application.evaluate(request);
        RemoteRiskDecisionVo repeated = application.evaluate(request);
        RiskDecision stored = store.queryByRequest("CREDIT", "REQ-STAGED-WAIT");

        assertAll(
            () -> assertEquals(ProcessStatus.WAITING_DATA.getCode(), waiting.getProcessStatus()),
            () -> assertFalse(waiting.getFinalFlag()),
            () -> assertEquals("WAITING_DATA", waiting.getExtensions().get("stageVerdicts") == null ? null
                : ((List<Map<String, Object>>) waiting.getExtensions().get("stageVerdicts")).get(0).get("verdict")),
            () -> assertEquals(waiting.getDecisionId(), waitingSnapshot.getDecisionId()),
            () -> assertEquals(1, waiting.getExtensions().get("attemptNo")),
            () -> assertEquals(waiting.getDecisionId(), recovered.getDecisionId()),
            () -> assertEquals("PASS", recovered.getRiskResult()),
            () -> assertTrue(recovered.getFinalFlag()),
            () -> assertEquals(2, recovered.getExtensions().get("attemptNo")),
            () -> assertEquals(0, new BigDecimal("680").compareTo(recovered.getRiskScore())),
            () -> assertEquals(1, store.decisionCount()),
            () -> assertEquals(compiled.artifactHash(), stored.getRuleArtifactHash()),
            () -> assertEquals(100L, stored.getReleaseId()),
            () -> assertTrue(waiting.getExtensions().get("stageVerdicts") != null),
            () -> assertEquals(2, ((List<?>) recovered.getExtensions().get("stageVerdicts")).size()),
            () -> assertEquals(2, attempts.get()),
            () -> assertEquals(2, fraudModelCalls.get())
        );
    }

    private StrategyDefinition stagedDefinition() {
        Map<String, Object> fraudConfig = Map.of("rules", List.of(
            Map.of("ruleCode", "FRAUD_PASS", "priority", 1, "defaultRow", true, "action", "PASS",
                "reasonCode", "FRAUD_PASS")));
        Map<String, Object> creditConfig = Map.of("rules", List.of(
            Map.of("ruleCode", "CREDIT_PASS", "priority", 1, "defaultRow", true, "action", "PASS",
                "reasonCode", "CREDIT_PASS")));
        Map<String, Object> fraudModel = new LinkedHashMap<>();
        fraudModel.put("modelVersionId", 601L);
        fraudModel.put("scoreTarget", "FRAUD");
        fraudModel.put("action", "NONE");
        fraudModel.put("degradePath", "WAITING_DATA");
        Map<String, Object> creditModel = new LinkedHashMap<>();
        creditModel.put("modelVersionId", 501L);
        creditModel.put("scoreTarget", "RISK");
        creditModel.put("action", "NONE");
        creditModel.put("degradePath", "MANUAL");
        return new StrategyDefinition("CREDIT_DEFAULT", "V5", "fraud_rule",
            List.of(StrategyNode.staged("fraud_rule", "RULE_SET", fraudConfig, "FRAUD"),
                StrategyNode.staged("fraud_model", "MODEL", fraudModel, "FRAUD"),
                StrategyNode.staged("credit_rule", "RULE_SET", creditConfig, "CREDIT"),
                StrategyNode.staged("credit_model", "MODEL", creditModel, "CREDIT")),
            List.of(StrategyEdge.between("fraud_rule", "fraud_model"),
                StrategyEdge.between("credit_rule", "credit_model")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))));
    }
}
