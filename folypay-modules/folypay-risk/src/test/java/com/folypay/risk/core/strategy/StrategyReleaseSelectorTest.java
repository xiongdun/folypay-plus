package com.folypay.risk.core.strategy;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.ValueType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("策略影子、灰度路由与固定版本会话")
class StrategyReleaseSelectorTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 12, 0);
    private final StrategyCompiler compiler = new StrategyCompiler();
    private final StrategyReleaseSelector selector = new StrategyReleaseSelector();

    @BeforeAll
    static void initializeJson() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("影子只记录差异且主结果仍由冠军产生")
    void shouldKeepShadowOutOfPrimaryResult() {
        StrategyRuntimeRelease champion = release(1, "V1", "100", "ONLINE", "ACTIVE", null, null, null, 100);
        StrategyRuntimeRelease shadow = release(2, "V2", "200", "SHADOW", "ACTIVE", null, null, null, 100);

        StrategyExecutionResult result = selector.select(List.of(champion, shadow), 1L, context("C-1", 1L, "APP", "A"))
            .execute(Map.of("amount", new BigDecimal("150")));

        assertAll(
            () -> assertEquals(1L, result.primary().releaseId()),
            () -> assertEquals(List.of("A", "C"), result.primary().executedNodeIds()),
            () -> assertEquals(1, result.shadows().size()),
            () -> assertEquals(2L, result.shadows().getFirst().result().releaseId()),
            () -> assertEquals(List.of("A", "B"), result.shadows().getFirst().result().executedNodeIds()),
            () -> assertTrue(result.shadows().getFirst().differentFromChampion())
        );
    }

    @Test
    @DisplayName("产品渠道客群必须同时匹配且稳定哈希路由不随机漂移")
    void shouldMatchScopeAndStableTraffic() {
        StrategyRuntimeRelease champion = release(1, "V1", "100", "ONLINE", "ACTIVE", null, null, null, 100);
        StrategyRuntimeRelease gray = release(2, "V2", "200", "GRAY", "ACTIVE", 10L, "APP", "A", 50);
        StrategyRouteContext matched = context("stable-key", 10L, "APP", "A");
        boolean first = selector.select(List.of(champion, gray), 1L, matched).releaseId() == 2L;
        for (int index = 0; index < 20; index++) {
            assertEquals(first, selector.select(List.of(champion, gray), 1L, matched).releaseId() == 2L);
        }
        List<Long> routed = new ArrayList<>();
        for (int index = 0; index < 200; index++) {
            routed.add(selector.select(List.of(champion, gray), 1L,
                context("customer-" + index, 10L, "APP", "A")).releaseId());
        }
        assertAll(
            () -> assertTrue(routed.contains(1L)),
            () -> assertTrue(routed.contains(2L)),
            () -> assertEquals(1L, selector.select(List.of(champion, gray), 1L,
                context("stable-key", 11L, "APP", "A")).releaseId()),
            () -> assertEquals(1L, selector.select(List.of(champion, gray), 1L,
                context("stable-key", 10L, "WEB", "A")).releaseId()),
            () -> assertEquals(1L, selector.select(List.of(champion, gray), 1L,
                context("stable-key", 10L, "APP", "B")).releaseId())
        );
    }

    @Test
    @DisplayName("未生效和暂停灰度均回退冠军")
    void shouldIgnoreInactiveGrayRelease() {
        StrategyRuntimeRelease champion = release(1, "V1", "100", "ONLINE", "ACTIVE", null, null, null, 100);
        StrategyRuntimeRelease paused = release(2, "V2", "200", "GRAY", "PAUSED", null, null, null, 100);
        StrategyRuntimeRelease future = new StrategyRuntimeRelease(3L, 1L, 3L, "V3",
            compiled("V3", "300").artifactHash(), "CREDIT", "NEW", "GRAY", "ACTIVE", "APPROVED",
            null, "", "", BigDecimal.valueOf(100), NOW.plusDays(1), null, compiled("V3", "300"));

        assertAll(
            () -> assertEquals(1L, selector.select(List.of(champion, paused), 1L,
                context("C-1", 1L, "APP", "A")).releaseId()),
            () -> assertEquals(1L, selector.select(List.of(champion, future), 1L,
                context("C-1", 1L, "APP", "A")).releaseId())
        );
    }

    @Test
    @DisplayName("并发切换发布时执行中的会话始终保持原releaseId和编译版本")
    void shouldNotDriftDuringConcurrentReleaseSwitch() throws Exception {
        StrategyRuntimeRelease oldRelease = release(1, "V1", "100", "ONLINE", "ACTIVE", null, null, null, 100);
        StrategyRuntimeRelease newRelease = release(2, "V2", "200", "ONLINE", "ACTIVE", null, null, null, 100);
        StrategyExecutionSession executing = selector.select(List.of(oldRelease), 1L,
            context("C-1", 1L, "APP", "A"));
        AtomicReference<StrategyExecutionSession> current = new AtomicReference<>(executing);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Future<String>> oldResults = new ArrayList<>();
            for (int index = 0; index < 40; index++) {
                oldResults.add(executor.submit(() -> {
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    StrategyExecutionSession session = executing;
                    StrategyExecutionResult result = session.execute(Map.of("amount", new BigDecimal("150")));
                    assertEquals(session.artifactHash(), result.primary().artifactHash());
                    return result.primary().releaseId() + ":" + result.primary().strategyVersion()
                        + ":" + result.primary().executedNodeIds();
                }));
            }
            Future<String> switched = executor.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                StrategyExecutionSession replacement = selector.select(List.of(oldRelease, newRelease), 2L,
                    context("C-2", 1L, "APP", "A"));
                current.set(replacement);
                StrategyExecutionResult result = current.get().execute(Map.of("amount", new BigDecimal("150")));
                return result.primary().releaseId() + ":" + result.primary().strategyVersion()
                    + ":" + result.primary().executedNodeIds();
            });
            start.countDown();
            for (Future<String> result : oldResults) {
                assertEquals("1:V1:[A, C]", result.get(10, TimeUnit.SECONDS));
            }
            assertEquals("2:V2:[A, B]", switched.get(10, TimeUnit.SECONDS));
            assertNotEquals(executing.artifactHash(), current.get().artifactHash());
            assertEquals("1:V1:[A, C]", executing.execute(Map.of("amount", new BigDecimal("150")))
                .primary().releaseId() + ":" + executing.execute(Map.of("amount", new BigDecimal("150")))
                .primary().strategyVersion() + ":" + executing.execute(Map.of("amount", new BigDecimal("150")))
                .primary().executedNodeIds());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private StrategyRouteContext context(String key, Long productId, String channel, String group) {
        return new StrategyRouteContext("CREDIT", productId, channel, group, key, NOW);
    }

    private StrategyRuntimeRelease release(long releaseId, String version, String threshold, String mode,
                                           String status, Long productId, String channel, String group, int rate) {
        CompiledStrategy compiled = compiled(version, threshold);
        return new StrategyRuntimeRelease(releaseId, 1L, releaseId, version, compiled.artifactHash(), "CREDIT",
            "NEW", mode, status, "APPROVED", productId, channel, group, BigDecimal.valueOf(rate),
            NOW.minusDays(1), null, compiled);
    }

    private CompiledStrategy compiled(String version, String threshold) {
        ComparisonCondition route = ComparisonCondition.of("amount", ValueType.DECIMAL,
            ConditionOperator.LT, threshold);
        return compiler.compile(new StrategyDefinition("risk", version, "A",
            List.of(StrategyNode.of("A", "RULE_SET"), StrategyNode.of("B", "LIMIT"),
                StrategyNode.of("C", "LIMIT")),
            List.of(new StrategyEdge("A", "B", route),
                new StrategyEdge("A", "C", com.folypay.risk.core.rule.LogicalCondition.of(
                    com.folypay.risk.core.rule.LogicalOperator.NOT, route)))));
    }
}
