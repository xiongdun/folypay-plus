package com.folypay.risk.core.decision;

import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache.ArtifactValidator;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache.BuiltArtifact;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.mapper.RiskExperimentMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 实时路由目录快照的批量构建、序列化和哈希稳定性测试。 */
class DecisionRouteSnapshotServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void buildsAndRoundTripsGenerationBoundRoutingSnapshot() {
        RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
        RiskStrategyReleaseMapper releaseMapper = mock(RiskStrategyReleaseMapper.class);
        RiskStrategyVersionMapper versionMapper = mock(RiskStrategyVersionMapper.class);
        RiskExperimentMapper experimentMapper = mock(RiskExperimentMapper.class);
        RiskDecisionArtifactCache artifactCache = mock(RiskDecisionArtifactCache.class);
        JsonMapper jsonMapper = JsonMapper.builder().build();
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(10L);
        strategy.setStrategyCode("CREDIT_DEFAULT");
        strategy.setSceneCode("CREDIT");
        strategy.setStrategyStatus("ENABLED");
        strategy.setCurrentReleaseId(1L);
        strategy.setCurrentVersion("V1");
        RiskStrategyRelease release = new RiskStrategyRelease();
        release.setReleaseId(1L);
        release.setStrategyId(10L);
        release.setStrategyVersionId(100L);
        release.setSceneCode("CREDIT");
        release.setReleaseType("NEW");
        release.setReleaseMode("ONLINE");
        release.setReleaseStatus("ACTIVE");
        release.setApprovalStatus("APPROVED");
        release.setTrafficRate(BigDecimal.valueOf(100));
        release.setEffectiveTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(100L);
        version.setStrategyId(10L);
        version.setVersionNo("V1");
        version.setVersionStatus("PUBLISHED");
        version.setArtifactHash("a".repeat(64));
        version.setVariableSetId(20L);
        version.setVariableSetVersion("VS1");
        version.setEngineVersion("ENGINE-1");
        RiskExperiment experiment = new RiskExperiment();
        experiment.setExperimentId(30L);
        experiment.setSceneCode("CREDIT");
        experiment.setChampionId(10L);
        experiment.setChallengerId(10L);
        experiment.setChallengerVersionId(101L);
        experiment.setTrafficRate(BigDecimal.TEN);
        experiment.setStartTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(strategyMapper.selectEnabledByScene("CREDIT")).thenReturn(strategy);
        when(releaseMapper.selectActiveByStrategyId(10L)).thenReturn(List.of(release));
        when(versionMapper.selectByIds(any())).thenReturn(List.of(version));
        when(experimentMapper.selectRunningByScene("CREDIT")).thenReturn(List.of(experiment));
        doAnswer(invocation -> {
            Supplier<BuiltArtifact<DecisionRouteSnapshot>> loader = invocation.getArgument(4);
            ArtifactValidator<DecisionRouteSnapshot> validator = invocation.getArgument(3);
            BuiltArtifact<DecisionRouteSnapshot> built = loader.get();
            validator.validate(built.payload(), built.artifactHash());
            String json = jsonMapper.writeValueAsString(built.payload());
            DecisionRouteSnapshot decoded = jsonMapper.readValue(json, DecisionRouteSnapshot.class);
            validator.validate(decoded, built.artifactHash());
            return decoded;
        }).when(artifactCache).getOrLoad(eq(RiskDecisionArtifactCache.Kind.ROUTE), eq("CREDIT"),
            eq(DecisionRouteSnapshot.class), any(), any());

        DecisionRouteSnapshot snapshot = new DecisionRouteSnapshotService(strategyMapper, releaseMapper,
            versionMapper, experimentMapper, artifactCache, jsonMapper).load("CREDIT");

        assertTrue(snapshot.version(100L).artifactHash().matches("[0-9a-f]{64}"));
        assertEquals("V1", snapshot.version(100L).versionNo());
        assertEquals(1, snapshot.releases().size());
        assertEquals(1, snapshot.experiments().size());
        assertEquals("VS1", snapshot.version(100L).variableSetVersion());
        verify(versionMapper).selectByIds(any());
        verify(experimentMapper).selectRunningByScene("CREDIT");
    }
}
