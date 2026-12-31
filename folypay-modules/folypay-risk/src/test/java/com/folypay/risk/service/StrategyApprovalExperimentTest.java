package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.strategy.ExperimentPromotionGate;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyGuardrailEvaluator;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskStrategyReleaseBo;
import com.folypay.risk.domain.vo.RiskExperimentVo;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;
import com.folypay.risk.mapper.RiskExperimentMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.impl.RiskExperimentServiceImpl;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("策略发布审批、定时生效与挑战者在线分流")
class StrategyApprovalExperimentTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 12, 0);

    private RiskStrategyReleaseMapper releaseMapper;
    private RiskStrategyMapper strategyMapper;
    private RiskStrategyVersionMapper versionMapper;
    private IRiskStrategyVersionService versionService;
    private RiskExperimentMapper experimentMapper;
    private RiskStrategyReleaseServiceImpl releaseService;
    private RiskExperimentServiceImpl experimentService;
    private Map<Long, RiskStrategyRelease> releases;
    private RiskStrategy strategy;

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
        experimentMapper = mock(RiskExperimentMapper.class);
        releases = new HashMap<>();
        releaseService = new RiskStrategyReleaseServiceImpl(releaseMapper, strategyMapper, versionMapper,
            versionService, new StrategyReleaseSelector(), new StrategyGuardrailEvaluator());
        ReflectionTestUtils.setField(releaseService, "experimentMapper", experimentMapper);
        experimentService = new RiskExperimentServiceImpl(experimentMapper, strategyMapper, versionMapper,
            versionService, releaseService, new ExperimentPromotionGate(), new StrategyReleaseSelector());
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
        strategy = new RiskStrategy();
        strategy.setStrategyId(1L);
        strategy.setStrategyCode("risk");
        strategy.setSceneCode("CREDIT");
        strategy.setCurrentReleaseId(10L);
        strategy.setCurrentVersion("V1");
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        RiskStrategyVersion version = version(100L, "V1");
        when(versionMapper.selectById(100L)).thenReturn(version);
        RiskStrategyVersion challengerVersion = version(101L, "V2");
        when(versionMapper.selectById(101L)).thenReturn(challengerVersion);
        when(versionMapper.selectByIds(any())).thenAnswer(invocation -> {
            List<Long> ids = invocation.getArgument(0);
            return ids.stream().map(versionMapper::selectById).filter(java.util.Objects::nonNull).toList();
        });
        when(strategyMapper.compareAndSwitchChampion(eq(1L), any(), anyLong(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("发布人自批被拒绝并记录违规，双人复核由第二位审批人完成")
    void shouldRejectSelfApprovalAndRequireDualReview() {
        RiskStrategyReleaseBo bo = releaseBo(100L, "GRAY");
        bo.setSubmitter("alice");
        bo.setRequiredApprovals(2);
        RiskStrategyReleaseVo created = releaseService.createRelease(bo);

        ServiceException self = assertThrows(ServiceException.class,
            () -> releaseService.approve(created.getReleaseId(), "alice", "自批"));
        RiskStrategyRelease entity = releases.get(created.getReleaseId());
        assertAll(
            () -> assertTrue(self.getMessage().contains("提交人")),
            () -> assertEquals("PENDING", entity.getApprovalStatus()),
            () -> assertTrue(entity.getApprovalHistoryJson().contains("SELF_APPROVAL_REJECTED"))
        );

        RiskStrategyReleaseVo first = releaseService.approve(created.getReleaseId(), "bob", "一核");
        assertEquals("PENDING_SECOND", first.getApprovalStatus());
        assertThrows(ServiceException.class, () -> releaseService.approve(created.getReleaseId(), "bob", "重复"));
        RiskStrategyReleaseVo second = releaseService.approve(created.getReleaseId(), "carol", "二核");
        assertAll(
            () -> assertEquals("APPROVED", second.getApprovalStatus()),
            () -> assertEquals("bob", second.getApprover()),
            () -> assertEquals("carol", second.getSecondApprover()),
            () -> assertTrue(second.getApprovalHistoryJson().contains("APPROVED_SECOND"))
        );
    }

    @Test
    @DisplayName("批准发布到计划时间才原子切换，在途会话固定原版本")
    void shouldActivateScheduledReleaseOnlyAtDueTime() {
        RiskStrategyReleaseBo bo = releaseBo(100L, "ONLINE");
        bo.setSubmitter("alice");
        bo.setRequiredApprovals(1);
        bo.setEffectiveTime(NOW.plusHours(1));
        RiskStrategyReleaseVo created = releaseService.createRelease(bo);
        releaseService.approve(created.getReleaseId(), "bob", "批准");

        RiskStrategyRelease previous = release(10L, 90L, "ONLINE", "ACTIVE");
        releases.put(10L, previous);
        RiskStrategyReleaseVo early = releaseService.activateAt(created.getReleaseId(), NOW);
        assertEquals("PENDING", early.getReleaseStatus());
        verify(strategyMapper, never()).compareAndSwitchChampion(anyLong(), any(), anyLong(), any());

        when(releaseMapper.selectDueReleases(NOW.plusHours(2))).thenReturn(List.of(releases.get(created.getReleaseId())));
        int activated = releaseService.activateDueReleases(NOW.plusHours(2));
        assertAll(
            () -> assertEquals(1, activated),
            () -> assertEquals("ACTIVE", releases.get(created.getReleaseId()).getReleaseStatus()),
            () -> verify(strategyMapper).compareAndSwitchChampion(eq(1L), eq(10L), eq(created.getReleaseId()), eq("V1"))
        );
    }

    @Test
    @DisplayName("挑战者按稳定哈希进入在线分流，范围不命中回落冠军，终止后新请求回落冠军")
    void shouldRouteChallengerStablyAndFallbackAfterTermination() {
        CompiledHolder holder = compiledPolicies();
        when(versionMapper.selectById(100L)).thenReturn(version(100L, "V1", holder.champion().artifactHash()));
        when(versionMapper.selectById(101L)).thenReturn(version(101L, "V2", holder.challenger().artifactHash()));
        RiskStrategyRelease championRelease = release(10L, 100L, "ONLINE", "ACTIVE");
        releases.put(10L, championRelease);
        when(releaseMapper.selectActiveByStrategyId(1L)).thenReturn(List.of(championRelease));
        when(versionService.getCompiledStrategy(100L)).thenReturn(holder.champion());
        when(versionService.getCompiledStrategy(101L)).thenReturn(holder.challenger());
        RiskExperiment experiment = experiment("RUNNING", new BigDecimal("100"));
        when(experimentMapper.selectRunningByScene("CREDIT")).thenReturn(List.of(experiment));
        when(experimentMapper.selectById(200L)).thenReturn(experiment);
        when(experimentMapper.updateById(any(RiskExperiment.class))).thenReturn(1);

        StrategyRouteContext route = new StrategyRouteContext("CREDIT", 10L, "APP", "A", "STABLE-1", NOW);
        StrategyExecutionSession first = releaseService.beginDecision(1L, route);
        StrategyExecutionSession second = releaseService.beginDecision(1L, route);
        StrategyExecutionSession outOfScope = releaseService.beginDecision(1L,
            new StrategyRouteContext("CREDIT", 11L, "APP", "A", "STABLE-1", NOW));
        assertAll(
            () -> assertEquals(200L, first.experimentId()),
            () -> assertEquals("CHALLENGER", first.experimentGroup()),
            () -> assertEquals(101L, first.strategyVersionId()),
            () -> assertEquals(first.strategyVersionId(), second.strategyVersionId()),
            () -> assertEquals("CHALLENGER", second.experimentGroup()),
            () -> assertEquals(100L, outOfScope.strategyVersionId()),
            () -> assertEquals(null, outOfScope.experimentId())
        );

        RiskExperimentVo terminated = experimentService.terminate(200L, "risk-ops", "指标恶化");
        when(experimentMapper.selectRunningByScene("CREDIT")).thenReturn(List.of());
        StrategyExecutionSession afterTermination = releaseService.beginDecision(1L, route);
        assertAll(
            () -> assertEquals("TERMINATED", terminated.getExperimentStatus()),
            () -> assertTrue(terminated.getResultSummary().contains("terminated")),
            () -> assertEquals(100L, afterTermination.strategyVersionId()),
            () -> assertEquals(null, afterTermination.experimentId())
        );
    }

    @Test
    @DisplayName("实验指标在观察期后不达标自动暂停挑战者流量")
    void shouldPauseExperimentWhenMetricsFailAfterObservation() {
        RiskExperiment experiment = experiment("RUNNING", new BigDecimal("10"));
        experiment.setStartTime(NOW.minusDays(3));
        experiment.setObservationDays(1);
        when(experimentMapper.selectById(200L)).thenReturn(experiment);
        when(experimentMapper.updateById(any(RiskExperiment.class))).thenReturn(1);
        var evaluation = new com.folypay.risk.domain.bo.RiskExperimentEvaluationBo();
        evaluation.setSampleCount(20L);
        evaluation.setMatureSampleCount(10L);
        evaluation.setMetrics(Map.of("badRate", new BigDecimal("0.20")));

        var result = experimentService.recordEvaluation(200L, evaluation);

        assertAll(
            () -> assertFalse(result.passed()),
            () -> assertEquals("PAUSED", experiment.getExperimentStatus()),
            () -> assertFalse(experimentService.isChallenger(200L,
                new StrategyRouteContext("CREDIT", 10L, "APP", "A", "S1", LocalDateTime.now())))
        );
    }

    private RiskStrategyReleaseBo releaseBo(Long versionId, String mode) {
        RiskStrategyReleaseBo bo = new RiskStrategyReleaseBo();
        bo.setStrategyId(1L);
        bo.setStrategyVersionId(versionId);
        bo.setSceneCode("CREDIT");
        bo.setReleaseMode(mode);
        bo.setTrafficRate(BigDecimal.TEN);
        bo.setEffectiveTime(NOW);
        return bo;
    }

    private RiskStrategyVersion version(Long id, String versionNo) {
        return version(id, versionNo, "hash-" + id);
    }

    private RiskStrategyVersion version(Long id, String versionNo, String artifactHash) {
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(id);
        version.setStrategyId(1L);
        version.setVersionNo(versionNo);
        version.setVersionStatus("PUBLISHED");
        version.setArtifactHash(artifactHash);
        version.setVariableSetId(5L);
        version.setVariableSetVersion("VS1");
        version.setEngineVersion("ENGINE-1");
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

    private RiskExperiment experiment(String status, BigDecimal trafficRate) {
        RiskExperiment experiment = new RiskExperiment();
        experiment.setExperimentId(200L);
        experiment.setExperimentCode("EXP-1");
        experiment.setSceneCode("CREDIT");
        experiment.setChampionId(1L);
        experiment.setChampionVersionId(100L);
        experiment.setChallengerId(1L);
        experiment.setChallengerVersionId(101L);
        experiment.setProductId(10L);
        experiment.setChannel("APP");
        experiment.setCustomerGroup("A");
        experiment.setTrafficRate(trafficRate);
        experiment.setStartTime(NOW.minusDays(1));
        experiment.setEndTime(NOW.plusDays(10));
        experiment.setObservationDays(1);
        experiment.setMetricDefinitionJson("{\"minMatureSamples\":5,\"metrics\":{\"badRate\":{\"max\":0.05}}}");
        experiment.setExperimentStatus(status);
        experiment.setSampleCount(0L);
        experiment.setMatureSampleCount(0L);
        return experiment;
    }

    private CompiledHolder compiledPolicies() {
        StrategyCompiler compiler = new StrategyCompiler(JsonMapper.builder().build());
        var champion = compiler.compile(new StrategyDefinition("risk", "V1", "A",
            List.of(StrategyNode.of("A", "RULE_SET")), List.of()));
        var challenger = compiler.compile(new StrategyDefinition("risk", "V2", "B",
            List.of(StrategyNode.of("B", "RULE_SET")), List.of()));
        return new CompiledHolder(champion, challenger);
    }

    private record CompiledHolder(com.folypay.risk.core.strategy.CompiledStrategy champion,
                                  com.folypay.risk.core.strategy.CompiledStrategy challenger) {
    }
}
