package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.decision.DecisionRouteSnapshot;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyGuardrailEvaluator;
import com.folypay.risk.core.strategy.StrategyGuardrailMetrics;
import com.folypay.risk.core.strategy.StrategyGuardrailResult;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRunResult;
import com.folypay.risk.core.strategy.StrategyShadowResult;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskStrategyReleaseBo;
import com.folypay.risk.domain.bo.RiskStrategyRollbackBo;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.impl.RiskStrategyReleaseServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("风险策略发布、回滚与护栏")
class RiskStrategyReleaseServiceImplTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 12, 0);
    private RiskStrategyReleaseMapper releaseMapper;
    private RiskStrategyMapper strategyMapper;
    private RiskStrategyVersionMapper versionMapper;
    private IRiskStrategyVersionService versionService;
    private RiskDecisionArtifactCache decisionCache;
    private RiskStrategyReleaseServiceImpl service;
    private Map<Long, RiskStrategyRelease> releases;

    @BeforeAll
    static void initializeUtilities() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @BeforeEach
    void setUp() {
        releaseMapper = mock(RiskStrategyReleaseMapper.class);
        strategyMapper = mock(RiskStrategyMapper.class);
        versionMapper = mock(RiskStrategyVersionMapper.class);
        versionService = mock(IRiskStrategyVersionService.class);
        decisionCache = mock(RiskDecisionArtifactCache.class);
        releases = new HashMap<>();
        service = new RiskStrategyReleaseServiceImpl(releaseMapper, strategyMapper, versionMapper, versionService,
            new StrategyReleaseSelector(), new StrategyGuardrailEvaluator());
        ReflectionTestUtils.setField(service, "decisionArtifactCache", decisionCache);
        when(releaseMapper.insert(any(RiskStrategyRelease.class))).thenAnswer(invocation -> {
            RiskStrategyRelease release = invocation.getArgument(0);
            releases.put(release.getReleaseId(), release);
            return 1;
        });
        when(releaseMapper.updateById(any(RiskStrategyRelease.class))).thenAnswer(invocation -> {
            RiskStrategyRelease release = invocation.getArgument(0);
            releases.put(release.getReleaseId(), release);
            return 1;
        });
        when(releaseMapper.selectById(anyLong())).thenAnswer(invocation -> releases.get(invocation.getArgument(0)));
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(1L);
        strategy.setStrategyCode("risk");
        strategy.setSceneCode("CREDIT");
        strategy.setCurrentReleaseId(2L);
        strategy.setCurrentVersion("V2");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
    }

    @Test
    @DisplayName("未经版本门禁批准不能创建发布申请")
    void shouldRejectReleaseCreationWhenVersionGateFails() {
        RiskStrategyVersion version = version(10L, "V2");
        when(versionMapper.selectById(10L)).thenReturn(version);
        doThrow(new ServiceException("回归未通过")).when(versionService).assertPublishable(10L, false);

        assertThrows(ServiceException.class, () -> service.createRelease(releaseBo(10L)));
        verify(releaseMapper, never()).insert(any(RiskStrategyRelease.class));
    }

    @Test
    @DisplayName("回滚创建独立发布记录，审批生效后保留历史并切换指针")
    void shouldRollbackThroughNewApprovedRelease() {
        RiskStrategyRelease current = release(2L, 20L, "ONLINE", "ACTIVE");
        releases.put(2L, current);
        RiskStrategyVersion target = version(10L, "V1");
        when(versionMapper.selectById(10L)).thenReturn(target);
        when(strategyMapper.compareAndSwitchChampion(eq(1L), eq(2L), anyLong(), eq("V1"))).thenReturn(true);
        RiskStrategyRollbackBo rollback = new RiskStrategyRollbackBo();
        rollback.setTargetVersionId(10L);
        rollback.setEffectiveTime(NOW);
        rollback.setReason("护栏越界回滚");

        RiskStrategyReleaseVo created = service.createRollback(2L, rollback);
        service.approve(created.getReleaseId(), "risk-admin", "批准回滚");
        RiskStrategyReleaseVo activated = service.activateAt(created.getReleaseId(), NOW);

        RiskStrategyRelease rollbackEntity = releases.get(created.getReleaseId());
        assertAll(
            () -> assertNotEquals(2L, created.getReleaseId()),
            () -> assertEquals("ROLLBACK", rollbackEntity.getReleaseType()),
            () -> assertEquals(10L, rollbackEntity.getRollbackTargetVersionId()),
            () -> assertEquals(2L, rollbackEntity.getPreviousReleaseId()),
            () -> assertEquals("ACTIVE", activated.getReleaseStatus()),
            () -> assertEquals("ROLLED_BACK", current.getReleaseStatus()),
            () -> assertEquals(2, releases.size())
        );
        verify(versionService).markPublished(10L, NOW);
        verify(decisionCache).advanceEpoch("release-activated:" + created.getReleaseId());
    }

    @Test
    @DisplayName("错误率护栏越界立即告警并停止继续放量")
    void shouldPauseRolloutWhenGuardrailIsBreached() {
        RiskStrategyRelease gray = release(3L, 30L, "GRAY", "ACTIVE");
        gray.setGuardrailJson("{\"maxErrorRate\":0.05,\"minPassRate\":0.20,\"maxLatencyMillis\":300}");
        releases.put(3L, gray);
        StrategyGuardrailMetrics metrics = new StrategyGuardrailMetrics(100L, new BigDecimal("0.30"),
            new BigDecimal("0.10"), 200L);

        StrategyGuardrailResult result = service.evaluateGuardrail(3L, metrics);

        assertAll(
            () -> assertFalse(result.passed()),
            () -> assertEquals(1, result.violations().size()),
            () -> assertEquals("PAUSED", gray.getReleaseStatus())
        );
        verify(decisionCache).advanceEpoch("release-guardrail-paused:3");
    }

    @Test
    @DisplayName("灰度暂停和停止均推进跨实例代际")
    void shouldAdvanceEpochWhenReleasePausedOrStopped() {
        RiskStrategyRelease gray = release(3L, 30L, "GRAY", "ACTIVE");
        releases.put(3L, gray);

        service.pause(3L);
        service.stop(3L);

        assertAll(
            () -> assertEquals("STOPPED", gray.getReleaseStatus()),
            () -> verify(decisionCache).advanceEpoch("release-paused:3"),
            () -> verify(decisionCache).advanceEpoch("release-stopped:3")
        );
    }

    @Test
    @DisplayName("固定会话执行后持久化影子差异且主结果不变")
    void shouldPersistShadowDifferenceWithoutChangingPrimaryResult() {
        RiskStrategyRelease shadowRelease = release(3L, 30L, "SHADOW", "ACTIVE");
        releases.put(3L, shadowRelease);
        StrategyExecutionSession session = mock(StrategyExecutionSession.class);
        StrategyRunResult primary = new StrategyRunResult(1L, 10L, "V1", "hash-1", "ONLINE", List.of("A"));
        StrategyRunResult shadow = new StrategyRunResult(3L, 30L, "V2", "hash-2", "SHADOW", List.of("B"));
        StrategyExecutionResult expected = new StrategyExecutionResult(primary,
            List.of(new StrategyShadowResult(shadow, true)));
        Map<String, Object> variables = Map.of("amount", 100);
        when(session.execute(variables)).thenReturn(expected);

        StrategyExecutionResult actual = service.executeDecision(session, variables);

        assertAll(
            () -> assertEquals(primary, actual.primary()),
            () -> assertEquals(1L, actual.primary().releaseId()),
            () -> assertEquals("ONLINE", actual.primary().releaseMode()),
            () -> assertTrue(shadowRelease.getShadowDiffSummary().contains("true"))
        );
    }

    @Test
    @DisplayName("生产决策使用代际路由快照固定发布和版本，不重复查询目录表")
    void shouldBeginDecisionFromGenerationBoundSnapshotWithoutDirectoryQueries() {
        CompiledStrategy compiled = new StrategyCompiler().compile(new StrategyDefinition("risk", "V1", "POLICY",
            List.of(new StrategyNode("POLICY", "RULE_SET", Map.of())), List.of()));
        when(versionService.getCompiledStrategy(100L)).thenReturn(compiled);
        DecisionRouteSnapshot snapshot = new DecisionRouteSnapshot("CREDIT",
            new DecisionRouteSnapshot.Strategy(1L, "risk", "CREDIT", "V1", 10L, "ENABLED"),
            List.of(new DecisionRouteSnapshot.Release(10L, 1L, 100L, "CREDIT", "NEW", "ONLINE", "ACTIVE",
                "APPROVED", null, "", "", BigDecimal.valueOf(100), NOW.minusDays(1), null)),
            List.of(new DecisionRouteSnapshot.Version(100L, 1L, "V1", "PUBLISHED", compiled.artifactHash(),
                5L, "VS1", "ENGINE-1", "")), List.of());
        StrategyRouteContext route = new StrategyRouteContext("CREDIT", 10L, "APP", "A", "SNAPSHOT-KEY", NOW);

        StrategyExecutionSession session = service.beginDecision(1L, route, snapshot);

        assertAll(
            () -> assertEquals(10L, session.releaseId()),
            () -> assertEquals(100L, session.strategyVersionId()),
            () -> assertEquals("V1", session.strategyVersion()),
            () -> assertEquals(compiled.artifactHash(), session.artifactHash())
        );
        verify(versionService).getCompiledStrategy(100L);
        verify(releaseMapper, never()).selectActiveByStrategyId(anyLong());
        verify(versionMapper, never()).selectByIds(any());
        verify(strategyMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("开启反欺诈阶段保护后拒绝旧授信版本回滚、允许含阶段版本回滚并拒绝FRAUD在线发布")
    void shouldGuardCreditFraudStageOnReleaseAndRollback() {
        ReflectionTestUtils.setField(service, "creditFraudStageRequired", true);
        RiskStrategyRelease current = release(2L, 20L, "ONLINE", "ACTIVE");
        releases.put(2L, current);
        RiskStrategyVersion legacy = version(10L, "V1");
        when(versionMapper.selectById(10L)).thenReturn(legacy);
        RiskStrategyRollbackBo rollback = new RiskStrategyRollbackBo();
        rollback.setTargetVersionId(10L);
        rollback.setEffectiveTime(NOW);
        rollback.setReason("回滚旧版本");

        ServiceException legacyRollback = assertThrows(ServiceException.class,
            () -> service.createRollback(2L, rollback));
        assertAll(
            () -> assertTrue(legacyRollback.getMessage().contains("反欺诈阶段"), legacyRollback::getMessage),
            () -> assertEquals(2L, current.getReleaseId()),
            () -> assertEquals("ACTIVE", current.getReleaseStatus()),
            () -> assertEquals(1, releases.size())
        );

        StrategyDefinitionCodec codec = new StrategyDefinitionCodec();
        RiskStrategyVersion staged = version(11L, "V3");
        staged.setVersionStatus("APPROVED");
        staged.setDefinitionJson(codec.toJson(new StrategyDefinition("risk", "V3", "A",
            List.of(StrategyNode.staged("A", "RULE_SET", Map.of("ruleSetId", 1), "FRAUD"),
                StrategyNode.staged("B", "LIMIT", Map.of(), "CREDIT")),
            List.of(StrategyEdge.between("A", "B")),
            List.of(StrategyStage.of("FRAUD"),
                StrategyStage.gated("CREDIT", "FRAUD", List.of("PASS"))))));
        when(versionMapper.selectById(11L)).thenReturn(staged);
        when(strategyMapper.compareAndSwitchChampion(eq(1L), eq(2L), anyLong(), eq("V3"))).thenReturn(true);
        rollback.setTargetVersionId(11L);
        RiskStrategyReleaseVo created = service.createRollback(2L, rollback);
        service.approve(created.getReleaseId(), "risk-admin", "批准回滚含阶段版本");
        RiskStrategyReleaseVo activated = service.activateAt(created.getReleaseId(), NOW);

        RiskStrategy fraudStrategy = new RiskStrategy();
        fraudStrategy.setStrategyId(2L);
        fraudStrategy.setStrategyCode("FRAUD_DEFAULT");
        fraudStrategy.setSceneCode("FRAUD");
        fraudStrategy.setCurrentReleaseId(5L);
        fraudStrategy.setCurrentVersion("V3");
        RiskStrategyVersion fraudVersion = version(30L, "V3");
        fraudVersion.setStrategyId(2L);
        when(strategyMapper.selectById(2L)).thenReturn(fraudStrategy);
        when(versionMapper.selectById(30L)).thenReturn(fraudVersion);
        RiskStrategyReleaseBo fraudRelease = releaseBo(30L);
        fraudRelease.setStrategyId(2L);
        fraudRelease.setSceneCode("FRAUD");
        fraudRelease.setReleaseMode("ONLINE");
        ServiceException fraudOnline = assertThrows(ServiceException.class,
            () -> service.createRelease(fraudRelease));

        assertAll(
            () -> assertEquals("ACTIVE", activated.getReleaseStatus()),
            () -> assertEquals("ROLLED_BACK", current.getReleaseStatus()),
            () -> assertTrue(fraudOnline.getMessage().contains("FRAUD"), fraudOnline::getMessage),
            () -> assertEquals(5L, fraudStrategy.getCurrentReleaseId()),
            () -> assertFalse(releases.values().stream().anyMatch(item -> item.getReleaseId() != null
                && item.getReleaseId().equals(fraudRelease.getReleaseId())))
        );
    }

    private RiskStrategyReleaseBo releaseBo(Long versionId) {
        RiskStrategyReleaseBo bo = new RiskStrategyReleaseBo();
        bo.setStrategyId(1L);
        bo.setStrategyVersionId(versionId);
        bo.setSceneCode("CREDIT");
        bo.setReleaseMode("GRAY");
        bo.setTrafficRate(BigDecimal.TEN);
        bo.setEffectiveTime(NOW);
        return bo;
    }

    private RiskStrategyVersion version(Long id, String versionNo) {
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(id);
        version.setStrategyId(1L);
        version.setVersionNo(versionNo);
        version.setVersionStatus("PUBLISHED");
        return version;
    }

    private RiskStrategyRelease release(Long id, Long versionId, String mode, String status) {
        RiskStrategyRelease release = new RiskStrategyRelease();
        release.setReleaseId(id);
        release.setReleaseNo("REL-" + id);
        release.setStrategyId(1L);
        release.setStrategyVersionId(versionId);
        release.setSceneCode("CREDIT");
        release.setReleaseType("NEW");
        release.setReleaseMode(mode);
        release.setReleaseStatus(status);
        release.setApprovalStatus("APPROVED");
        release.setTrafficRate(BigDecimal.valueOf(100));
        release.setEffectiveTime(NOW.minusDays(1));
        return release;
    }
}
