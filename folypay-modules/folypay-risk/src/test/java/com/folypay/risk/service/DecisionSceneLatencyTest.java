package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.config.properties.RiskLatencyProperties;
import com.folypay.risk.core.decision.DecisionChainExecutor;
import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionRequestValidator;
import com.folypay.risk.core.decision.DecisionVersionResolver;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.core.variable.ExternalVariableProvider;
import com.folypay.risk.core.variable.DerivedExpression;
import com.folypay.risk.core.variable.DerivedVariableResolver;
import com.folypay.risk.core.variable.ExternalVariableResolver;
import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableResolutionEngine;
import com.folypay.risk.core.variable.VariableResolutionResult;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;
import com.folypay.risk.support.DecisionTestFixture;
import com.folypay.risk.support.InMemoryRiskDecisionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("额度调整/贷后决策场景、时延预算与并行数据源")
class DecisionSceneLatencyTest {

    private final DecisionRequestValidator validator = new DecisionRequestValidator();

    @Test
    @DisplayName("额度调整与贷后场景缺少必要上下文被拒绝，不按默认策略放行")
    void shouldRejectMissingSceneContext() {
        RemoteRiskDecisionBo adjust = DecisionTestFixture.request("REQ-ADJ-1");
        adjust.setSceneCode("LIMIT_ADJUST");
        adjust.getContextSnapshot().clear();
        ServiceException adjustError = assertThrows(ServiceException.class, () -> validator.validate(adjust));
        assertTrue(adjustError.getMessage().contains("额度调整决策缺少必要上下文"));

        adjust.getContextSnapshot().put("contractNo", "CT-1");
        adjust.getContextSnapshot().put("currentAmount", "10000");
        ServiceException targetError = assertThrows(ServiceException.class, () -> validator.validate(adjust));
        assertTrue(targetError.getMessage().contains("当前额度与目标额度"));

        adjust.getContextSnapshot().put("targetAmount", "20000");
        validator.validate(adjust);

        RemoteRiskDecisionBo postloan = DecisionTestFixture.request("REQ-PL-1");
        postloan.setSceneCode("POSTLOAN");
        postloan.setBizNo("");
        postloan.getContextSnapshot().clear();
        ServiceException postloanError = assertThrows(ServiceException.class, () -> validator.validate(postloan));
        assertTrue(postloanError.getMessage().contains("贷后风险决策缺少必要上下文"));

        postloan.getContextSnapshot().put("loanNo", "LN-1");
        postloan.getContextSnapshot().put("overdueDays", 3);
        validator.validate(postloan);
    }

    @Test
    @DisplayName("额度调整与贷后场景独立路由策略并保存各自场景证据")
    void shouldRouteAndPersistIsolatedScenes() {
        for (String scene : List.of("LIMIT_ADJUST", "POSTLOAN")) {
            InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
            DecisionTestFixture fixture = new DecisionTestFixture(store);
            DecisionApplicationService application = fixture.applicationService(fixture.realChain);
            RemoteRiskDecisionBo request = sceneRequest(scene, "REQ-" + scene);

            RemoteRiskDecisionVo response = application.evaluate(request);

            assertAll(
                () -> assertEquals("SUCCESS", response.getProcessStatus()),
                () -> assertEquals("PASS", response.getRiskResult()),
                () -> assertEquals(scene, response.getExtensions().get("sceneCode")),
                () -> assertEquals(scene, store.queryByRequest(scene, request.getRequestId()).getSceneCode()),
                () -> assertEquals(1, store.finalDecisionCount())
            );
        }
    }

    @Test
    @DisplayName("超过场景时延预算返回等待数据并可原请求恢复为最终结论")
    void shouldReturnWaitingOnBudgetExceededAndResumeSameRequest() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        AtomicInteger calls = new AtomicInteger();
        DecisionChainExecutor slowFirstAttempt = context -> {
            if (calls.incrementAndGet() == 1) {
                try {
                    Thread.sleep(20L);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            fixture.realChain.execute(context);
        };
        DecisionApplicationService application = fixture.applicationService(slowFirstAttempt);
        RiskLatencyProperties properties = new RiskLatencyProperties();
        properties.setDefaultBudgetMs(5);
        ReflectionTestUtils.setField(application, "latencyProperties", properties);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-BUDGET-WAIT");

        RemoteRiskDecisionVo waiting = application.evaluate(request);
        RemoteRiskDecisionVo resumed = application.evaluate(request);
        RemoteRiskDecisionVo repeated = application.evaluate(request);

        assertAll(
            () -> assertEquals("WAITING_DATA", waiting.getProcessStatus()),
            () -> assertEquals(null, waiting.getRiskResult()),
            () -> assertEquals("LATENCY_BUDGET_EXCEEDED", waiting.getWaitReason()),
            () -> assertEquals(5L, waiting.getLatencyBudgetMs()),
            () -> assertEquals(1, waiting.getExtensions().get("attemptNo")),
            () -> assertEquals("SUCCESS", resumed.getProcessStatus()),
            () -> assertEquals("PASS", resumed.getRiskResult()),
            () -> assertTrue(resumed.getFinalFlag()),
            () -> assertEquals(2, resumed.getExtensions().get("attemptNo")),
            () -> assertEquals(2, repeated.getExtensions().get("attemptNo")),
            () -> assertEquals(1, store.decisionCount()),
            () -> assertEquals(1, store.finalDecisionCount())
        );
    }

    @Test
    @DisplayName("独立外部数据源变量并行解析且结果与顺序解析一致")
    void shouldResolveIndependentExternalVariablesInParallel() {
        ExternalVariableProvider provider = (definition, context) -> {
            try {
                Thread.sleep(80L);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            return VariableSnapshot.present(new BigDecimal("1"), Instant.now(), Instant.now());
        };
        VariableResolutionEngine engine = new VariableResolutionEngine(
            List.of(new ExternalVariableResolver(provider), new DerivedVariableResolver()));
        List<VariableDefinition> definitions = List.of(
            new VariableDefinition("extA", "NUMBER", VariableSource.EXTERNAL, "BUREAU", "V1", List.of(), null, null),
            new VariableDefinition("extB", "NUMBER", VariableSource.EXTERNAL, "DEVICE", "V1", List.of(), null, null),
            new VariableDefinition("derived", "NUMBER", VariableSource.DERIVED, "DERIVED", "V1", List.of("extA", "extB"),
                new DerivedExpression.Reference("extA"), null));
        VariableResolutionContext context = new VariableResolutionContext(Instant.now(), "2001", "OFF-1", Map.of());

        long start = System.nanoTime();
        VariableResolutionResult result = engine.resolveParallel(definitions, context, 4);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        assertAll(
            () -> assertNotNull(result.values().get("extA")),
            () -> assertNotNull(result.values().get("extB")),
            () -> assertEquals(List.of("extA", "extB", "derived"), result.executionOrder()),
            () -> assertTrue(elapsedMs < 150L, "两个80ms外部数据源应并行完成，实际耗时=" + elapsedMs)
        );
    }

    @Test
    @DisplayName("技术链记录每个阶段真实耗时并随决策返回预算与等待字段")
    void shouldRecordStageTimingsAndExposeLatencyFields() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        List<Map<String, Long>> captured = new java.util.ArrayList<>();
        DecisionTestFixture fixture = new DecisionTestFixture(store, context -> {
            Map<String, Long> stages = new java.util.LinkedHashMap<>();
            context.getStageTimings().forEach((name, timing) -> stages.put(name, timing.costTimeMs()));
            captured.add(stages);
            context.setEvidencePersisted(true);
        });
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        RiskLatencyProperties properties = new RiskLatencyProperties();
        properties.setDefaultBudgetMs(1000);
        ReflectionTestUtils.setField(application, "latencyProperties", properties);

        RemoteRiskDecisionVo response = application.evaluate(DecisionTestFixture.request("REQ-STAGE-TIMING"));

        Map<String, Long> stages = captured.getFirst();
        assertAll(
            () -> assertTrue(stages.keySet().containsAll(List.of("decisionInit", "requestValidate", "versionResolve",
                "variablePrepare", "strategyExecute", "decisionArbitrate", "evidencePersist"))),
            () -> assertTrue(stages.values().stream().allMatch(value -> value != null && value >= 0L)),
            () -> assertEquals(1000L, response.getLatencyBudgetMs()),
            () -> assertEquals("", response.getWaitReason()),
            () -> assertEquals("SUCCESS", response.getProcessStatus())
        );
    }

    @Test
    @DisplayName("额度调整与贷后场景按各自启用策略ID独立路由，不串用其他场景")
    void shouldIsolateStrategyRoutingBetweenScenes() {
        RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
        RiskStrategyVersionMapper versionMapper = mock(RiskStrategyVersionMapper.class);
        IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);
        RiskStrategy adjustStrategy = new RiskStrategy();
        adjustStrategy.setStrategyId(21L);
        adjustStrategy.setSceneCode("LIMIT_ADJUST");
        RiskStrategy postloanStrategy = new RiskStrategy();
        postloanStrategy.setStrategyId(22L);
        postloanStrategy.setSceneCode("POSTLOAN");
        when(strategyMapper.selectEnabledByScene("LIMIT_ADJUST")).thenReturn(adjustStrategy);
        when(strategyMapper.selectEnabledByScene("POSTLOAN")).thenReturn(postloanStrategy);
        when(releaseService.beginDecision(eq(21L), any(StrategyRouteContext.class)))
            .thenThrow(new ServiceException("stop-adjust"));
        when(releaseService.beginDecision(eq(22L), any(StrategyRouteContext.class)))
            .thenThrow(new ServiceException("stop-postloan"));
        DecisionVersionResolver resolver = new DecisionVersionResolver(strategyMapper, versionMapper, releaseService);

        ServiceException adjustError = assertThrows(ServiceException.class,
            () -> resolver.resolve(sceneContext("LIMIT_ADJUST")));
        ServiceException postloanError = assertThrows(ServiceException.class,
            () -> resolver.resolve(sceneContext("POSTLOAN")));

        assertAll(
            () -> assertTrue(adjustError.getMessage().contains("stop-adjust")),
            () -> assertTrue(postloanError.getMessage().contains("stop-postloan")),
            () -> verify(releaseService).beginDecision(eq(21L), org.mockito.ArgumentMatchers.argThat(
                route -> "LIMIT_ADJUST".equals(route.sceneCode()))),
            () -> verify(releaseService).beginDecision(eq(22L), org.mockito.ArgumentMatchers.argThat(
                route -> "POSTLOAN".equals(route.sceneCode()))),
            () -> verify(strategyMapper, never()).selectEnabledByScene("CREDIT")
        );
    }

    private DecisionContext sceneContext(String scene) {
        RemoteRiskDecisionBo request = sceneRequest(scene, "REQ-ROUTE-" + scene);
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(1L);
        decision.setSceneCode(scene);
        decision.setRequestId(request.getRequestId());
        decision.setCustomerId(request.getCustomerId());
        decision.setProductId(request.getProductId());
        decision.setChannel(request.getChannelCode());
        decision.setCustomerGroup("");
        decision.setDecisionTime(request.getOccurredAt());
        return new DecisionContext(request, decision);
    }

    private RemoteRiskDecisionBo sceneRequest(String scene, String requestId) {
        RemoteRiskDecisionBo request = DecisionTestFixture.request(requestId);
        request.setSceneCode(scene);
        request.setBizType(scene);
        if ("LIMIT_ADJUST".equals(scene)) {
            request.getContextSnapshot().put("contractNo", "CT-1001");
            request.getContextSnapshot().put("currentAmount", new BigDecimal("10000"));
            request.getContextSnapshot().put("targetAmount", new BigDecimal("15000"));
        } else {
            request.getContextSnapshot().put("loanNo", "LN-1001");
            request.getContextSnapshot().put("eventType", "OVERDUE");
            request.getContextSnapshot().put("overdueDays", 5);
        }
        return request;
    }
}
