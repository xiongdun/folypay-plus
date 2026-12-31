package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.FirstBatchCreditAdmissionCatalog;
import com.folypay.risk.core.strategy.ShadowDiffSummary;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyGuardrailEvaluator;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyShadowDiff;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskStrategyReleaseBo;
import com.folypay.risk.domain.bo.RiskStrategyRollbackBo;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;
import com.folypay.risk.domain.vo.RiskStrategyShadowDiffVo;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyShadowDiffMapper;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("首批准入策略影子差异、灰度切换、全量晋级与回滚")
class FirstBatchCreditAdmissionLifecycleTest {

    private static final LocalDateTime EFFECTIVE = LocalDateTime.of(2026, 1, 1, 0, 0);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 12, 0);
    private static final long STRATEGY_ID = 10L;
    private static final long BASELINE_VERSION_ID = 100L;
    private static final long ADMISSION_VERSION_ID = 200L;
    private static final long BASELINE_RELEASE_ID = 1L;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final StrategyDefinitionCodec codec = new StrategyDefinitionCodec(jsonMapper);
    private final StrategyCompiler compiler = new StrategyCompiler(jsonMapper);

    private Map<Long, RiskStrategyRelease> releases;
    private List<RiskStrategyShadowDiff> insertedDiffs;
    private Map<Long, RiskStrategyVersion> versions;
    private RiskStrategy strategy;
    private RiskStrategyVersion baselineVersion;
    private RiskStrategyVersion admissionVersion;
    private RiskStrategyReleaseServiceImpl releaseService;
    private IRiskStrategyVersionService versionService;
    private String baselineHash;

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
        releases = new HashMap<>();
        insertedDiffs = new ArrayList<>();
        versions = new HashMap<>();
        RiskStrategyReleaseMapper releaseMapper = releaseMapper();
        RiskStrategyMapper strategyMapper = strategyMapper();
        RiskStrategyVersionMapper versionMapper = mock(RiskStrategyVersionMapper.class);
        RiskStrategyShadowDiffMapper shadowDiffMapper = shadowDiffMapper();
        versionService = mock(IRiskStrategyVersionService.class);
        releaseService = new RiskStrategyReleaseServiceImpl(releaseMapper, strategyMapper, versionMapper,
            versionService, new StrategyReleaseSelector(), new StrategyGuardrailEvaluator());
        ReflectionTestUtils.setField(releaseService, "shadowDiffMapper", shadowDiffMapper);

        StrategyDefinition baselineDefinition = new StrategyDefinition("CREDIT_DEFAULT", "V1", "POLICY",
            List.of(new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of())),
                StrategyNode.of("LIMIT", "LIMIT"), StrategyNode.of("PRICING", "PRICING")),
            List.of(StrategyEdge.between("POLICY", "LIMIT"), StrategyEdge.between("LIMIT", "PRICING")));
        StrategyDefinition admissionDefinition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE, FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION, 21L);
        CompiledStrategy baselineCompiled = compiler.compile(baselineDefinition);
        CompiledStrategy admissionCompiled = compiler.compile(admissionDefinition);
        baselineHash = baselineCompiled.artifactHash();

        strategy = new RiskStrategy();
        strategy.setStrategyId(STRATEGY_ID);
        strategy.setStrategyCode("CREDIT_DEFAULT");
        strategy.setSceneCode("CREDIT");
        strategy.setStrategyType("DAG");
        strategy.setCurrentVersion("V1");
        strategy.setCurrentReleaseId(BASELINE_RELEASE_ID);
        strategy.setStrategyStatus("ENABLED");

        baselineVersion = version(BASELINE_VERSION_ID, "V1", "PUBLISHED", baselineDefinition, baselineCompiled);
        admissionVersion = version(ADMISSION_VERSION_ID, "V2", "APPROVED", admissionDefinition, admissionCompiled);
        versions.put(BASELINE_VERSION_ID, baselineVersion);
        versions.put(ADMISSION_VERSION_ID, admissionVersion);
        when(versionMapper.selectById(anyLong())).thenAnswer(inv -> versions.get(inv.getArgument(0)));
        when(versionMapper.selectByIds(any())).thenAnswer(inv -> {
            List<Long> ids = inv.getArgument(0);
            return ids.stream().map(versions::get).filter(java.util.Objects::nonNull).toList();
        });
        when(versionService.getCompiledStrategy(BASELINE_VERSION_ID)).thenReturn(baselineCompiled);
        when(versionService.getCompiledStrategy(ADMISSION_VERSION_ID)).thenReturn(admissionCompiled);
        doAnswer(inv -> {
            RiskStrategyVersion version = versions.get(inv.getArgument(0));
            if (version != null) {
                version.setVersionStatus("PUBLISHED");
            }
            return null;
        }).when(versionService).markPublished(anyLong(), any());

        RiskStrategyRelease baselineRelease = release(BASELINE_RELEASE_ID, BASELINE_VERSION_ID, "ONLINE", "ACTIVE");
        baselineRelease.setReleaseNo("REL-CREDIT-DEFAULT-V1");
        releases.put(baselineRelease.getReleaseId(), baselineRelease);
    }

    @Test
    @DisplayName("影子验证记录差异聚合、灰度按产品范围路由、全量替换基线并保留历史版本，回滚恢复V1")
    void shouldVerifyShadowGrayOnlineAndRollbackWithHistory() {
        RiskStrategyReleaseVo shadowCreated = publish(releaseBo("SHADOW", null, null, null, 100,
            "REL-CREDIT-ADMISSION-V2-SHADOW"), "risk-checker");
        long shadowReleaseId = shadowCreated.getReleaseId();
        StrategyExecutionSession shadowSession = releaseService.beginDecision(STRATEGY_ID,
            route(10L, "APP", "", "REQ-CASH-1", NOW));
        StrategyExecutionResult cashResult = releaseService.executeDecision(shadowSession,
            Map.of("applyAmount", new BigDecimal("10000")));
        StrategyExecutionSession installmentSession = releaseService.beginDecision(STRATEGY_ID,
            route(11L, "WEB", "", "REQ-INSTALLMENT-2", NOW));
        releaseService.executeDecision(installmentSession, Map.of("productType", "INSTALLMENT"));
        ShadowDiffSummary shadowSummary = releaseService.summarizeShadowDiff(shadowReleaseId, null, null);
        List<RiskStrategyShadowDiffVo> diffSamples = releaseService.queryShadowDiff(shadowReleaseId, null, null);

        assertAll(
            () -> assertEquals("ACTIVE", shadowCreated.getReleaseStatus()),
            () -> assertEquals(BASELINE_RELEASE_ID, shadowSession.releaseId()),
            () -> assertEquals("V1", shadowSession.strategyVersion()),
            () -> assertEquals(List.of("POLICY", "LIMIT", "PRICING"), cashResult.primary().executedNodeIds()),
            () -> assertEquals(1, cashResult.shadows().size()),
            () -> assertTrue(cashResult.shadows().getFirst().differentFromChampion()),
            () -> assertEquals(List.of("A_CARD_SCORE", "LIMIT", "PRICING", "ADMISSION_RULES"),
                cashResult.shadows().getFirst().result().executedNodeIds()),
            () -> assertEquals(2, insertedDiffs.size()),
            () -> assertEquals(BASELINE_RELEASE_ID, insertedDiffs.getFirst().getChampionReleaseId()),
            () -> assertEquals("V2", insertedDiffs.getFirst().getStrategyVersion()),
            () -> assertEquals("Y", insertedDiffs.getFirst().getDifferentFlag()),
            () -> assertEquals("N", insertedDiffs.getFirst().getFailedFlag()),
            () -> assertEquals(2, shadowSummary.totalCount()),
            () -> assertEquals(2, shadowSummary.differenceCount()),
            () -> assertEquals(0, shadowSummary.failureCount()),
            () -> assertEquals(2L, shadowSummary.conclusionChangeDistribution().get("CHANGED")),
            () -> assertEquals("V2", shadowSummary.strategyVersion()),
            () -> assertEquals(1L, shadowSummary.byProduct().get("10")),
            () -> assertEquals(1L, shadowSummary.byProduct().get("11")),
            () -> assertEquals(1L, shadowSummary.byChannel().get("APP")),
            () -> assertEquals(1L, shadowSummary.byChannel().get("WEB")),
            () -> assertEquals(2L, shadowSummary.byDate().get("2026-12-26")),
            () -> assertEquals(2, diffSamples.size()),
            () -> assertEquals(STRATEGY_ID, strategy.getStrategyId()),
            () -> assertEquals(BASELINE_RELEASE_ID, strategy.getCurrentReleaseId()),
            () -> assertEquals("V1", strategy.getCurrentVersion()),
            () -> assertTrue(releases.get(shadowReleaseId).getShadowDiffSummary().contains("differentFromChampion"))
        );

        releaseService.stop(shadowReleaseId);
        assertAll(
            () -> assertEquals("STOPPED", releases.get(shadowReleaseId).getReleaseStatus()),
            () -> assertEquals(2, releaseService.summarizeShadowDiff(shadowReleaseId, null, null).totalCount())
        );

        RiskStrategyReleaseVo gray = publish(releaseBo("GRAY", 10L, "APP", "", 100,
            "REL-CREDIT-ADMISSION-V2-GRAY"), "risk-checker");
        StrategyExecutionSession grayInScope = releaseService.beginDecision(STRATEGY_ID,
            route(10L, "APP", "", "REQ-GRAY-IN", NOW));
        StrategyExecutionSession grayOtherProduct = releaseService.beginDecision(STRATEGY_ID,
            route(11L, "APP", "", "REQ-GRAY-OTHER-PRODUCT", NOW));
        StrategyExecutionSession grayOtherChannel = releaseService.beginDecision(STRATEGY_ID,
            route(10L, "WEB", "", "REQ-GRAY-OTHER-CHANNEL", NOW));
        StrategyExecutionResult grayResult = releaseService.executeDecision(grayInScope,
            Map.of("applyAmount", new BigDecimal("10000")));

        assertAll(
            () -> assertEquals("ACTIVE", gray.getReleaseStatus()),
            () -> assertEquals(BASELINE_RELEASE_ID, strategy.getCurrentReleaseId()),
            () -> assertEquals(gray.getReleaseId(), grayInScope.releaseId()),
            () -> assertEquals("V2", grayInScope.strategyVersion()),
            () -> assertEquals(BASELINE_RELEASE_ID, grayOtherProduct.releaseId()),
            () -> assertEquals("V1", grayOtherProduct.strategyVersion()),
            () -> assertEquals(BASELINE_RELEASE_ID, grayOtherChannel.releaseId()),
            () -> assertEquals(List.of("A_CARD_SCORE", "LIMIT", "PRICING", "ADMISSION_RULES"),
                grayResult.primary().executedNodeIds())
        );

        releaseService.stop(gray.getReleaseId());
        RiskStrategyReleaseVo online = publish(releaseBo("ONLINE", null, null, null, 100,
            "REL-CREDIT-ADMISSION-V2-ONLINE"), "risk-checker");
        long onlineReleaseId = online.getReleaseId();

        assertAll(
            () -> assertEquals("ACTIVE", online.getReleaseStatus()),
            () -> assertEquals(onlineReleaseId, strategy.getCurrentReleaseId()),
            () -> assertEquals("V2", strategy.getCurrentVersion()),
            () -> assertEquals("FINISHED", releases.get(BASELINE_RELEASE_ID).getReleaseStatus()),
            () -> assertEquals("PUBLISHED", baselineVersion.getVersionStatus()),
            () -> assertEquals(baselineHash, baselineVersion.getArtifactHash()),
            () -> assertEquals("PUBLISHED", admissionVersion.getVersionStatus()),
            () -> assertEquals(ADMISSION_VERSION_ID, releases.get(onlineReleaseId).getStrategyVersionId())
        );
        StrategyExecutionSession onlineSession = releaseService.beginDecision(STRATEGY_ID,
            route(11L, "WEB", "", "REQ-ONLINE", NOW));
        StrategyExecutionSession inFlightBeforeRollback = releaseService.beginDecision(STRATEGY_ID,
            route(10L, "APP", "", "REQ-IN-FLIGHT", NOW));
        assertAll(
            () -> assertEquals(onlineReleaseId, onlineSession.releaseId()),
            () -> assertEquals("V2", onlineSession.strategyVersion()),
            () -> assertEquals(onlineReleaseId, onlineSession.championReleaseId())
        );

        RiskStrategyRollbackBo rollbackBo = new RiskStrategyRollbackBo();
        rollbackBo.setTargetVersionId(BASELINE_VERSION_ID);
        rollbackBo.setEffectiveTime(NOW);
        rollbackBo.setReason("影子与灰度验证后回滚基线版本");
        RiskStrategyReleaseVo rollback = releaseService.createRollback(onlineReleaseId, rollbackBo);
        releaseService.approve(rollback.getReleaseId(), "risk-checker", "批准回滚基线版本");
        RiskStrategyReleaseVo activatedRollback = releaseService.activateAt(rollback.getReleaseId(), NOW);
        StrategyExecutionResult inFlightResult = releaseService.executeDecision(inFlightBeforeRollback,
            Map.of("applyAmount", new BigDecimal("10000")));
        StrategyExecutionSession afterRollback = releaseService.beginDecision(STRATEGY_ID,
            route(10L, "APP", "", "REQ-AFTER-ROLLBACK", NOW));

        assertAll(
            () -> assertNotEquals(onlineReleaseId, rollback.getReleaseId()),
            () -> assertEquals("ROLLBACK", rollback.getReleaseType()),
            () -> assertEquals(onlineReleaseId, rollback.getPreviousReleaseId()),
            () -> assertEquals("ACTIVE", activatedRollback.getReleaseStatus()),
            () -> assertEquals(rollback.getReleaseId(), strategy.getCurrentReleaseId()),
            () -> assertEquals("V1", strategy.getCurrentVersion()),
            () -> assertEquals("ROLLED_BACK", releases.get(onlineReleaseId).getReleaseStatus()),
            () -> assertEquals("FINISHED", releases.get(BASELINE_RELEASE_ID).getReleaseStatus()),
            () -> assertEquals("PUBLISHED", baselineVersion.getVersionStatus()),
            () -> assertEquals(baselineHash, baselineVersion.getArtifactHash()),
            () -> assertEquals("PUBLISHED", admissionVersion.getVersionStatus()),
            () -> assertEquals(rollback.getReleaseId(), afterRollback.releaseId()),
            () -> assertEquals("V1", afterRollback.strategyVersion()),
            () -> assertEquals(onlineReleaseId, inFlightResult.primary().releaseId()),
            () -> assertEquals("V2", inFlightResult.primary().strategyVersion()),
            () -> assertEquals(2, releaseService.summarizeShadowDiff(shadowReleaseId, null, null).totalCount()),
            () -> assertFalse(releaseService.queryShadowDiff(shadowReleaseId, null, null).isEmpty())
        );
    }

    private RiskStrategyReleaseVo publish(RiskStrategyReleaseBo bo, String approver) {
        RiskStrategyReleaseVo created = releaseService.createRelease(bo);
        releaseService.approve(created.getReleaseId(), approver, "批准发布");
        return releaseService.activateAt(created.getReleaseId(), NOW);
    }

    private RiskStrategyReleaseBo releaseBo(String mode, Long productId, String channel, String customerGroup,
                                            int trafficRate, String releaseNo) {
        RiskStrategyReleaseBo bo = new RiskStrategyReleaseBo();
        bo.setReleaseNo(releaseNo);
        bo.setStrategyId(STRATEGY_ID);
        bo.setStrategyVersionId(ADMISSION_VERSION_ID);
        bo.setSceneCode("CREDIT");
        bo.setSubmitter("risk-maker");
        bo.setRequiredApprovals(1);
        bo.setReleaseMode(mode);
        bo.setProductId(productId);
        bo.setChannel(channel);
        bo.setCustomerGroup(customerGroup);
        bo.setTrafficRate(BigDecimal.valueOf(trafficRate));
        bo.setGuardrailJson("{}");
        bo.setEffectiveTime(EFFECTIVE);
        bo.setRemark("首批准入发布验证");
        return bo;
    }

    private StrategyRouteContext route(Long productId, String channel, String customerGroup, String routeKey,
                                       LocalDateTime decisionTime) {
        return new StrategyRouteContext("CREDIT", productId, channel, customerGroup, routeKey, decisionTime);
    }

    private RiskStrategyVersion version(long id, String versionNo, String status, StrategyDefinition definition,
                                        CompiledStrategy compiled) {
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(id);
        version.setStrategyId(STRATEGY_ID);
        version.setVersionNo(versionNo);
        version.setVersionStatus(status);
        version.setDefinitionJson(codec.toJson(definition));
        version.setArtifactUri("db://strategies/CREDIT_DEFAULT/" + versionNo);
        version.setArtifactHash(compiled.artifactHash());
        version.setEngineVersion("ENGINE-1");
        version.setStaticCheckStatus("PASSED");
        version.setDependencyCheckStatus("PASSED");
        version.setRegressionStatus("PASSED");
        return version;
    }

    private RiskStrategyRelease release(long id, long versionId, String mode, String status) {
        RiskStrategyRelease release = new RiskStrategyRelease();
        release.setReleaseId(id);
        release.setReleaseNo("REL-" + id);
        release.setStrategyId(STRATEGY_ID);
        release.setStrategyVersionId(versionId);
        release.setSceneCode("CREDIT");
        release.setReleaseType("NEW");
        release.setReleaseMode(mode);
        release.setReleaseStatus(status);
        release.setApprovalStatus("APPROVED");
        release.setSubmitter("system-baseline");
        release.setApprover("system-baseline");
        release.setApprovalTime(EFFECTIVE);
        release.setTrafficRate(BigDecimal.valueOf(100));
        release.setGuardrailJson("{}");
        release.setEffectiveTime(EFFECTIVE);
        release.setActualStartTime("ACTIVE".equals(status) ? EFFECTIVE : null);
        return release;
    }

    private RiskStrategyReleaseMapper releaseMapper() {
        RiskStrategyReleaseMapper mapper = mock(RiskStrategyReleaseMapper.class);
        when(mapper.insert(any(RiskStrategyRelease.class))).thenAnswer(inv -> {
            RiskStrategyRelease release = inv.getArgument(0);
            releases.put(release.getReleaseId(), release);
            return 1;
        });
        when(mapper.updateById(any(RiskStrategyRelease.class))).thenAnswer(inv -> {
            RiskStrategyRelease release = inv.getArgument(0);
            releases.put(release.getReleaseId(), release);
            return 1;
        });
        when(mapper.selectById(anyLong())).thenAnswer(inv -> releases.get(inv.getArgument(0)));
        when(mapper.selectByReleaseNo(any(String.class))).thenAnswer(inv -> releases.values().stream()
            .filter(release -> inv.getArgument(0).equals(release.getReleaseNo())).findFirst().orElse(null));
        when(mapper.selectActiveByStrategyId(anyLong())).thenAnswer(inv -> releases.values().stream()
            .filter(release -> release.getStrategyId().equals(inv.getArgument(0)))
            .filter(release -> "ACTIVE".equals(release.getReleaseStatus())
                && "APPROVED".equals(release.getApprovalStatus()))
            .sorted(java.util.Comparator.comparing(RiskStrategyRelease::getReleaseId)).toList());
        when(mapper.selectByStrategyId(anyLong())).thenAnswer(inv -> releases.values().stream()
            .filter(release -> release.getStrategyId().equals(inv.getArgument(0)))
            .sorted(java.util.Comparator.comparing(RiskStrategyRelease::getReleaseId)).toList());
        return mapper;
    }

    private RiskStrategyMapper strategyMapper() {
        RiskStrategyMapper mapper = mock(RiskStrategyMapper.class);
        when(mapper.selectById(STRATEGY_ID)).thenAnswer(inv -> strategy);
        when(mapper.compareAndSwitchChampion(any(Long.class), any(), anyLong(), any(String.class)))
            .thenAnswer(inv -> {
                Long expectedReleaseId = inv.getArgument(1);
                Long newReleaseId = inv.getArgument(2);
                String versionNo = inv.getArgument(3);
                if (expectedReleaseId != null && !expectedReleaseId.equals(strategy.getCurrentReleaseId())) {
                    return false;
                }
                strategy.setCurrentReleaseId(newReleaseId);
                strategy.setCurrentVersion(versionNo);
                return true;
            });
        return mapper;
    }

    private RiskStrategyShadowDiffMapper shadowDiffMapper() {
        RiskStrategyShadowDiffMapper mapper = mock(RiskStrategyShadowDiffMapper.class);
        when(mapper.insert(any(RiskStrategyShadowDiff.class))).thenAnswer(inv -> {
            insertedDiffs.add(inv.getArgument(0));
            return 1;
        });
        when(mapper.selectByReleaseAndTime(any(Long.class), any(), any())).thenAnswer(inv -> {
            Long releaseId = inv.getArgument(0);
            LocalDateTime start = inv.getArgument(1);
            LocalDateTime end = inv.getArgument(2);
            return insertedDiffs.stream()
                .filter(item -> releaseId.equals(item.getReleaseId()))
                .filter(item -> start == null || !item.getDecisionTime().isBefore(start))
                .filter(item -> end == null || !item.getDecisionTime().isAfter(end))
                .toList();
        });
        return mapper;
    }
}
