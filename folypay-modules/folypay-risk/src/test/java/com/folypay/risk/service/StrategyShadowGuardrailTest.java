package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.ShadowDiffSummary;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyGuardrailEvaluator;
import com.folypay.risk.core.strategy.StrategyGuardrailMetrics;
import com.folypay.risk.core.strategy.StrategyGuardrailMetricsCollector;
import com.folypay.risk.core.strategy.StrategyGuardrailResult;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRuntimeRelease;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyShadowDiff;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.vo.RiskStrategyShadowDiffVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("影子差异持久化聚合与护栏自动采集")
class StrategyShadowGuardrailTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 12, 0);

    private RiskStrategyReleaseMapper releaseMapper;
    private RiskStrategyMapper strategyMapper;
    private RiskStrategyVersionMapper versionMapper;
    private IRiskStrategyVersionService versionService;
    private RiskStrategyShadowDiffMapper shadowDiffMapper;
    private RiskStrategyReleaseServiceImpl releaseService;
    private Map<Long, RiskStrategyRelease> releases;
    private List<RiskStrategyShadowDiff> insertedDiffs;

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
        shadowDiffMapper = mock(RiskStrategyShadowDiffMapper.class);
        releases = new HashMap<>();
        insertedDiffs = new ArrayList<>();
        releaseService = new RiskStrategyReleaseServiceImpl(releaseMapper, strategyMapper, versionMapper,
            versionService, new StrategyReleaseSelector(), new StrategyGuardrailEvaluator());
        ReflectionTestUtils.setField(releaseService, "shadowDiffMapper", shadowDiffMapper);
        when(releaseMapper.updateById(any(RiskStrategyRelease.class))).thenAnswer(invocation -> {
            RiskStrategyRelease release = invocation.getArgument(0);
            releases.put(release.getReleaseId(), release);
            return 1;
        });
        when(releaseMapper.selectById(any(Long.class)))
            .thenAnswer(invocation -> releases.get(invocation.getArgument(0)));
        when(shadowDiffMapper.insert(any(RiskStrategyShadowDiff.class))).thenAnswer(invocation -> {
            RiskStrategyShadowDiff diff = invocation.getArgument(0);
            insertedDiffs.add(diff);
            return 1;
        });
        when(shadowDiffMapper.selectByReleaseAndTime(any(Long.class), any(), any())).thenAnswer(invocation -> {
            Long releaseId = invocation.getArgument(0);
            LocalDateTime start = invocation.getArgument(1);
            LocalDateTime end = invocation.getArgument(2);
            return insertedDiffs.stream()
                .filter(item -> releaseId.equals(item.getReleaseId()))
                .filter(item -> start == null || !item.getDecisionTime().isBefore(start))
                .filter(item -> end == null || !item.getDecisionTime().isAfter(end))
                .toList();
        });
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(10L);
        strategy.setStrategyCode("shadow-policy");
        strategy.setSceneCode("CREDIT");
        strategy.setCurrentReleaseId(1L);
        when(strategyMapper.selectById(10L)).thenReturn(strategy);
        when(versionMapper.selectById(30L)).thenReturn(version(30L, "V2"));
        when(versionMapper.selectById(40L)).thenReturn(version(40L, "V3"));
    }

    @Test
    @DisplayName("百笔影子执行逐请求保留差异并按版本产品渠道时间聚合")
    void shouldPersistAllShadowDiffsAndAggregate() {
        CompiledStrategy championCompiled = compile("V1", "A", null);
        CompiledStrategy shadowCompiled = compile("V2", "S", null);
        RiskStrategyRelease shadowRelease = release(3L, 30L, "SHADOW", "ACTIVE");
        releases.put(3L, shadowRelease);
        StrategyRuntimeRelease champion = runtime(1L, 100L, "V1", "ONLINE", championCompiled);
        StrategyRuntimeRelease shadow = runtime(3L, 30L, "V2", "SHADOW", shadowCompiled);

        for (int i = 0; i < 100; i++) {
            StrategyRouteContext route = new StrategyRouteContext("CREDIT", i % 2 == 0 ? 10L : 11L,
                i % 2 == 0 ? "APP" : "WEB", "", "REQ-" + i, NOW.plusDays(i % 2));
            StrategyExecutionSession session = new StrategyReleaseSelector().select(List.of(champion, shadow), 1L,
                route);
            releaseService.executeDecision(session, Map.of("baseScore", new BigDecimal("700")));
        }

        List<RiskStrategyShadowDiffVo> samples = releaseService.queryShadowDiff(3L, null, null);
        ShadowDiffSummary summary = releaseService.summarizeShadowDiff(3L, null, null);
        assertAll(
            () -> assertEquals(100, insertedDiffs.size()),
            () -> assertEquals(100, samples.size()),
            () -> assertEquals(100, summary.totalCount()),
            () -> assertEquals(100, summary.differenceCount()),
            () -> assertEquals(0, summary.failureCount()),
            () -> assertEquals(100L, summary.conclusionChangeDistribution().get("CHANGED")),
            () -> assertEquals("V2", summary.strategyVersion()),
            () -> assertEquals(50L, summary.byProduct().get("10")),
            () -> assertEquals(50L, summary.byProduct().get("11")),
            () -> assertEquals(50L, summary.byChannel().get("APP")),
            () -> assertEquals(50L, summary.byChannel().get("WEB")),
            () -> assertEquals(50L, summary.byDate().get("2026-12-26")),
            () -> assertEquals(50L, summary.byDate().get("2026-12-27")),
            () -> assertEquals("Y", samples.getFirst().getDifferentFlag()),
            () -> assertEquals("[\"A\"]", samples.getFirst().getChampionNodesJson()),
            () -> assertEquals("[\"S\"]", samples.getFirst().getShadowNodesJson()),
            () -> assertTrue(shadowRelease.getShadowDiffSummary().contains("true"))
        );
    }

    @Test
    @DisplayName("影子执行异常记录失败原因不影响冠军主结果")
    void shouldIsolateShadowFailureFromPrimaryDecision() {
        CompiledStrategy championCompiled = compile("V1", "A", null);
        CompiledStrategy brokenShadow = compile("V3", "S", ComparisonCondition.of("amount", ValueType.DECIMAL,
            ConditionOperator.GE, "100"));
        RiskStrategyRelease shadowRelease = release(4L, 40L, "SHADOW", "ACTIVE");
        releases.put(4L, shadowRelease);
        StrategyRuntimeRelease champion = runtime(1L, 100L, "V1", "ONLINE", championCompiled);
        StrategyRuntimeRelease shadow = runtime(4L, 40L, "V3", "SHADOW", brokenShadow);
        StrategyRouteContext route = new StrategyRouteContext("CREDIT", 10L, "APP", "", "REQ-FAIL", NOW);
        StrategyExecutionSession session = new StrategyReleaseSelector().select(List.of(champion, shadow), 1L, route);

        StrategyExecutionResult result = releaseService.executeDecision(session,
            Map.of("amount", "not-a-number"));

        assertAll(
            () -> assertEquals(List.of("A"), result.primary().executedNodeIds()),
            () -> assertEquals(1, result.shadows().size()),
            () -> assertTrue(result.shadows().getFirst().failed()),
            () -> assertTrue(result.shadows().getFirst().failureReason() != null
                && !result.shadows().getFirst().failureReason().isBlank()),
            () -> assertEquals(1, insertedDiffs.size()),
            () -> assertEquals("Y", insertedDiffs.getFirst().getFailedFlag()),
            () -> assertFalse(insertedDiffs.getFirst().getFailureReason().isBlank())
        );
        ShadowDiffSummary summary = releaseService.summarizeShadowDiff(4L, null, null);
        assertEquals(1L, summary.failureCount());
        assertEquals(1L, summary.conclusionChangeDistribution().get("FAILED"));
    }

    @Test
    @DisplayName("护栏指标从决策证据自动采集并通过率命中率错误率时延越界自动暂停")
    void shouldCollectMetricsAutomaticallyAndPauseOnBreach() {
        RiskDecisionMapper decisionMapper = mock(RiskDecisionMapper.class);
        LocalDateTime start = NOW.minusDays(1);
        LocalDateTime end = NOW;
        when(decisionMapper.selectByReleaseAndTime(3L, start, end)).thenReturn(List.of(
            decision("PASS", "SUCCESS", "", 100L, "[\"RULE_A\"]"),
            decision("PASS", "SUCCESS", "", 200L, "[\"NO_RULE_HIT\"]"),
            decision("", "FAIL", "ERR", 300L, "[\"NO_RULE_HIT\"]"),
            decision("REJECT", "SUCCESS", "", 400L, "[\"RULE_B\"]")));
        StrategyGuardrailMetricsCollector collector = new StrategyGuardrailMetricsCollector(decisionMapper);

        StrategyGuardrailMetrics metrics = collector.collect(3L, start, end);

        assertAll(
            () -> assertEquals(4L, metrics.sampleCount()),
            () -> assertEquals(0, new BigDecimal("0.5").compareTo(metrics.passRate())),
            () -> assertEquals(0, new BigDecimal("0.25").compareTo(metrics.errorRate())),
            () -> assertEquals(0, new BigDecimal("0.5").compareTo(metrics.hitRate())),
            () -> assertEquals(400L, metrics.p99LatencyMillis())
        );

        RiskStrategyRelease release = release(7L, 30L, "GRAY", "ACTIVE");
        release.setPreviousReleaseId(6L);
        release.setGuardrailJson("{\"minPassRate\":0.8,\"maxErrorRate\":0.05,\"minHitRate\":0.5,"
            + "\"maxHitRate\":0.95,\"maxLatencyMillis\":100}");
        releases.put(7L, release);
        StrategyGuardrailMetricsCollector metricsCollector = mock(StrategyGuardrailMetricsCollector.class);
        ReflectionTestUtils.setField(releaseService, "guardrailMetricsCollector", metricsCollector);
        AtomicReference<String> expected = new AtomicReference<>("通过率");
        when(metricsCollector.collect(eq(7L), any(), any())).thenAnswer(invocation -> switch (expected.get()) {
            case "通过率" -> new StrategyGuardrailMetrics(10L, new BigDecimal("0.10"), BigDecimal.ZERO, 80L,
                new BigDecimal("0.50"));
            case "命中率" -> new StrategyGuardrailMetrics(10L, new BigDecimal("0.90"), BigDecimal.ZERO, 80L,
                new BigDecimal("0.10"));
            case "错误率" -> new StrategyGuardrailMetrics(10L, new BigDecimal("0.90"), new BigDecimal("0.20"), 80L,
                new BigDecimal("0.50"));
            default -> new StrategyGuardrailMetrics(10L, new BigDecimal("0.90"), BigDecimal.ZERO, 500L,
                new BigDecimal("0.50"));
        });

        for (String violation : List.of("通过率", "命中率", "错误率", "P99时延")) {
            release.setReleaseStatus("ACTIVE");
            expected.set(violation);
            StrategyGuardrailResult result = releaseService.evaluateGuardrailAutomatically(7L, start, end);
            assertAll(
                () -> assertFalse(result.passed(), violation),
                () -> assertTrue(result.violations().stream().anyMatch(item -> item.contains(violation)), violation),
                () -> assertTrue(result.rollbackRecommended(), violation),
                () -> assertTrue(result.rollbackSuggestion().contains("6"), violation),
                () -> assertEquals("PAUSED", release.getReleaseStatus(), violation)
            );
        }
    }

    private RiskDecision decision(String riskResult, String processStatus, String errorCode, long cost,
                                  String reasonCodes) {
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(cost);
        decision.setReleaseId(3L);
        decision.setRiskResult(riskResult);
        decision.setProcessStatus(processStatus);
        decision.setErrorCode(errorCode);
        decision.setCostTime(cost);
        decision.setReasonCodes(reasonCodes);
        return decision;
    }

    private CompiledStrategy compile(String version, String nodeId, ComparisonCondition edgeCondition) {
        StrategyCompiler compiler = new StrategyCompiler(JsonMapper.builder().build());
        if (edgeCondition == null) {
            return compiler.compile(new StrategyDefinition("shadow-policy", version, nodeId,
                List.of(StrategyNode.of(nodeId, "RULE_SET")), List.of()));
        }
        return compiler.compile(new StrategyDefinition("shadow-policy", version, nodeId,
            List.of(StrategyNode.of(nodeId, "RULE_SET"), StrategyNode.of("T", "RULE_SET")),
            List.of(new StrategyEdge(nodeId, "T", edgeCondition))));
    }

    private RiskStrategyVersion version(Long id, String versionNo) {
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(id);
        version.setStrategyId(10L);
        version.setVersionNo(versionNo);
        version.setVersionStatus("PUBLISHED");
        return version;
    }

    private RiskStrategyRelease release(Long id, Long versionId, String mode, String status) {
        RiskStrategyRelease release = new RiskStrategyRelease();
        release.setReleaseId(id);
        release.setReleaseNo("REL-" + id);
        release.setStrategyId(10L);
        release.setStrategyVersionId(versionId);
        release.setSceneCode("CREDIT");
        release.setReleaseType("NEW");
        release.setReleaseMode(mode);
        release.setReleaseStatus(status);
        release.setApprovalStatus("APPROVED");
        release.setTrafficRate(BigDecimal.valueOf(100));
        release.setEffectiveTime(NOW.minusDays(2));
        return release;
    }

    private StrategyRuntimeRelease runtime(Long releaseId, Long versionId, String version, String mode,
                                           CompiledStrategy compiled) {
        return new StrategyRuntimeRelease(releaseId, 10L, versionId, version, compiled.artifactHash(), "CREDIT",
            "NEW", mode, "ACTIVE", "APPROVED", null, "", "", BigDecimal.valueOf(100), NOW.minusDays(2), null,
            compiled);
    }
}
