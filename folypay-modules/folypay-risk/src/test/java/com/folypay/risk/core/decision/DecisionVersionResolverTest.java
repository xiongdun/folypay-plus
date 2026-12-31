package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRuntimeRelease;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.support.DecisionTestFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("在线发布路由与单笔版本固定")
class DecisionVersionResolverTest {

    private final RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
    private final RiskStrategyVersionMapper versionMapper = mock(RiskStrategyVersionMapper.class);
    private final IRiskStrategyReleaseService releaseService = mock(IRiskStrategyReleaseService.class);

    @Test
    @DisplayName("版本解析通过beginDecision并固定选中发布和变量集")
    void shouldResolveApprovedReleaseAndFreezeSession() {
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(10L);
        strategy.setSceneCode("CREDIT");
        when(strategyMapper.selectEnabledByScene("CREDIT")).thenReturn(strategy);
        StrategyExecutionSession session = session();
        when(releaseService.beginDecision(eq(10L), any(StrategyRouteContext.class))).thenReturn(session);
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(100L);
        version.setVersionNo("SV1");
        version.setVariableSetId(200L);
        version.setVariableSetVersion("VS1");
        version.setEngineVersion("ENGINE-1");
        when(versionMapper.selectById(100L)).thenReturn(version);
        DecisionContext context = context();
        DecisionVersion resolved = new DecisionVersionResolver(strategyMapper, versionMapper, releaseService)
            .resolve(context);

        assertAll(
            () -> assertSame(session, context.getStrategySession()),
            () -> assertEquals(1L, resolved.releaseId()),
            () -> assertEquals("SV1", resolved.strategyVersion()),
            () -> assertEquals("VS1", resolved.variableSetVersion()),
            () -> assertEquals("OFFLINE-V1", resolved.offlineDataVersion()),
            () -> assertEquals(session.artifactHash(), resolved.ruleArtifactVersion()),
            () -> assertEquals(200L, context.getDecision().getVariableSetId()),
            () -> assertEquals("REAL", context.getDecision().getExecutionMode())
        );
        verify(releaseService).beginDecision(eq(10L), any(StrategyRouteContext.class));
    }

    @Test
    @DisplayName("无批准发布时明确失败且不提供默认版本")
    void shouldFailWhenNoApprovedReleaseExists() {
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(10L);
        strategy.setSceneCode("CREDIT");
        when(strategyMapper.selectEnabledByScene("CREDIT")).thenReturn(strategy);
        when(releaseService.beginDecision(eq(10L), any(StrategyRouteContext.class)))
            .thenThrow(new ServiceException("当前场景没有可用的冠军发布"));

        DecisionContext context = context();
        DecisionVersionResolver resolver = new DecisionVersionResolver(strategyMapper, versionMapper, releaseService);
        assertAll(
            () -> assertThrows(ServiceException.class, () -> resolver.resolve(context)),
            () -> assertNull(context.getStrategySession()),
            () -> assertNull(context.getVersion())
        );
    }

    @Test
    @DisplayName("生产路由从代际快照解析，不再为启用策略和选中版本额外访问数据库")
    void shouldResolveFromGenerationBoundSnapshotWithoutDirectoryQueries() {
        StrategyExecutionSession session = session();
        DecisionRouteSnapshot snapshot = new DecisionRouteSnapshot("CREDIT",
            new DecisionRouteSnapshot.Strategy(10L, "CREDIT_DEFAULT", "CREDIT", "SV1", 1L, "ENABLED"),
            List.of(), List.of(new DecisionRouteSnapshot.Version(100L, 10L, "SV1", "PUBLISHED",
                session.artifactHash(), 200L, "VS1", "ENGINE-1", "")), List.of());
        DecisionRouteSnapshotService routeSnapshotService = mock(DecisionRouteSnapshotService.class);
        when(routeSnapshotService.load("CREDIT")).thenReturn(snapshot);
        when(releaseService.beginDecision(eq(10L), any(StrategyRouteContext.class), same(snapshot)))
            .thenReturn(session);
        DecisionVersionResolver resolver = new DecisionVersionResolver(strategyMapper, versionMapper, releaseService);
        ReflectionTestUtils.setField(resolver, "routeSnapshotService", routeSnapshotService);
        DecisionContext context = context();

        DecisionVersion resolved = resolver.resolve(context);

        assertAll(
            () -> assertEquals(1L, resolved.releaseId()),
            () -> assertEquals("SV1", resolved.strategyVersion()),
            () -> assertEquals("VS1", resolved.variableSetVersion()),
            () -> assertSame(session, context.getStrategySession())
        );
        verify(strategyMapper, never()).selectEnabledByScene(any());
        verify(versionMapper, never()).selectById(any());
        verify(releaseService).beginDecision(eq(10L), any(StrategyRouteContext.class), same(snapshot));
    }

    static StrategyExecutionSession session() {
        CompiledStrategy compiled = new StrategyCompiler().compile(new StrategyDefinition("10", "SV1", "POLICY",
            List.of(new StrategyNode("POLICY", "RULE_SET", java.util.Map.of())), List.of()));
        StrategyRuntimeRelease champion = new StrategyRuntimeRelease(1L, 10L, 100L, "SV1",
            compiled.artifactHash(), "CREDIT", "NEW", "ONLINE", "ACTIVE", "APPROVED", null, "", "",
            new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 0, 0), null, compiled);
        StrategyRouteContext route = new StrategyRouteContext("CREDIT", 3001L, "APP", "", "REQ-RELEASE",
            LocalDateTime.of(2026, 12, 15, 12, 0));
        return new StrategyReleaseSelector().select(List.of(champion), 1L, route);
    }

    static DecisionContext context() {
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-RELEASE");
        request.getContextSnapshot().put("offlineDataVersion", "OFFLINE-V1");
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(900L);
        decision.setSceneCode(request.getSceneCode());
        decision.setRequestId(request.getRequestId());
        decision.setCustomerId(request.getCustomerId());
        decision.setProductId(request.getProductId());
        decision.setChannel(request.getChannelCode());
        decision.setCustomerGroup("");
        decision.setDecisionTime(request.getOccurredAt());
        decision.setRequestTime(LocalDateTime.of(2026, 12, 15, 11, 59));
        decision.setAttemptNo(1);
        return new DecisionContext(request, decision);
    }
}
