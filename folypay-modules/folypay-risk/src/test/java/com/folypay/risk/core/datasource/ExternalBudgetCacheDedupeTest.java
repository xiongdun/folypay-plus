package com.folypay.risk.core.datasource;

import com.folypay.risk.config.properties.RiskExternalDataProperties;
import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskDatasourceLog;
import com.folypay.risk.domain.RiskExternalBudget;
import com.folypay.risk.domain.RiskExternalCache;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.mapper.RiskExternalBudgetMapper;
import com.folypay.risk.mapper.RiskExternalCacheMapper;
import com.folypay.risk.service.ExternalBudgetService;
import com.folypay.risk.service.ExternalCacheService;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("外部数据预算配额、主体缓存与同决策去重")
class ExternalBudgetCacheDedupeTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    private static final String API_KEY = "env-only-secret-key";
    private static final String PURPOSE = "CREDIT_RISK";
    private static final Set<String> SCOPES = Set.of("BUREAU_CREDIT", "BASIC");

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final List<RiskDatasourceLog> logs = new ArrayList<>();
    private final List<ExternalDataAlert> alerts = new ArrayList<>();
    private ExecutorService executor;
    private DataSourceGateway gateway;

    @BeforeEach
    void setUp() {
        executor = Executors.newVirtualThreadPerTaskExecutor();
        gateway = new DataSourceGateway(logs::add, executor, Clock.fixed(NOW, ZoneOffset.UTC), 10,
            Duration.ofMinutes(1));
    }

    @AfterEach
    void tearDown() {
        gateway.close();
        executor.shutdownNow();
    }

    @Test
    @DisplayName("预算服务按配额原子占用、阈值告警、达到上限后拒绝新调用并支持释放")
    void shouldEnforceQuotaThresholdAndRelease() {
        RiskExternalBudgetMapper mapper = mock(RiskExternalBudgetMapper.class);
        AtomicReference<RiskExternalBudget> row = new AtomicReference<>();
        AtomicLong ids = new AtomicLong(0);
        when(mapper.selectEffective(anyString(), anyString(), any(), anyString(), any())).thenAnswer(inv -> row.get());
        when(mapper.insert(any(RiskExternalBudget.class))).thenAnswer(inv -> {
            RiskExternalBudget budget = inv.getArgument(0);
            budget.setBudgetId(ids.incrementAndGet());
            row.set(budget);
            return 1;
        });
        when(mapper.tryConsume(any(), any(), any())).thenAnswer(inv -> {
            RiskExternalBudget budget = row.get();
            BigDecimal fee = inv.getArgument(1);
            if (budget == null || "EXCEEDED".equals(budget.getBudgetStatus())) {
                return 0;
            }
            if (budget.getQuotaLimit() > 0 && budget.getUsedCount() >= budget.getQuotaLimit()) {
                return 0;
            }
            if (budget.getCostLimit().signum() > 0 && budget.getCostAmount().add(fee).compareTo(budget.getCostLimit()) > 0) {
                return 0;
            }
            budget.setUsedCount(budget.getUsedCount() + 1);
            budget.setCostAmount(budget.getCostAmount().add(fee));
            boolean exceeded = (budget.getQuotaLimit() > 0 && budget.getUsedCount() >= budget.getQuotaLimit())
                || (budget.getCostLimit().signum() > 0 && budget.getCostAmount().compareTo(budget.getCostLimit()) >= 0);
            budget.setBudgetStatus(exceeded ? "EXCEEDED" : "ACTIVE");
            return 1;
        });
        when(mapper.updateById(any(RiskExternalBudget.class))).thenAnswer(inv -> {
            row.set(inv.getArgument(0));
            return 1;
        });
        when(mapper.release(any(), any(), any())).thenAnswer(inv -> {
            RiskExternalBudget budget = row.get();
            if (budget == null) {
                return 0;
            }
            budget.setUsedCount(Math.max(0, budget.getUsedCount() - 1));
            budget.setCostAmount(budget.getCostAmount().subtract(inv.getArgument(1)).max(BigDecimal.ZERO));
            budget.setBudgetStatus("ACTIVE");
            return 1;
        });
        ExternalBudgetService service = new ExternalBudgetService(mapper);
        RiskExternalDataProperties.Provider config = new RiskExternalDataProperties.Provider();
        config.setDailyQuota(2);
        config.setDailyBudget(BigDecimal.ZERO);
        config.setAlertThreshold(new BigDecimal("0.5"));

        ExternalBudgetService.Reservation first = service.reserve("BUREAU_CREDIT_REPORT", "CREDIT", 1L,
            new BigDecimal("1.25"), config, NOW);
        ExternalBudgetService.Reservation second = service.reserve("BUREAU_CREDIT_REPORT", "CREDIT", 1L,
            new BigDecimal("1.25"), config, NOW);
        ExternalBudgetService.Reservation third = service.reserve("BUREAU_CREDIT_REPORT", "CREDIT", 1L,
            new BigDecimal("1.25"), config, NOW);

        assertAll(
            () -> assertTrue(first.allowed()),
            () -> assertTrue(first.alertRequired()),
            () -> assertTrue(first.throttled()),
            () -> assertEquals("BUDGET_THRESHOLD_REACHED", first.reason()),
            () -> assertEquals("THROTTLED", first.budgetStatus()),
            () -> assertEquals(1L, first.usedCount()),
            () -> assertTrue(second.allowed()),
            () -> assertTrue(second.alertRequired()),
            () -> assertFalse(second.throttled()),
            () -> assertEquals("BUDGET_REACHED", second.reason()),
            () -> assertEquals("EXCEEDED", second.budgetStatus()),
            () -> assertEquals(2L, second.usedCount()),
            () -> assertFalse(third.allowed()),
            () -> assertEquals("BUDGET_EXCEEDED", third.reason()),
            () -> assertEquals(2L, row.get().getUsedCount())
        );
        service.release(second, NOW);
        verify(mapper).release(second.budgetId(), new BigDecimal("1.25"),
            LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
        row.set(null);
        ExternalBudgetService.Reservation unlimited = service.reserve("BUREAU_CREDIT_REPORT", "CREDIT", 1L,
            BigDecimal.ZERO, new RiskExternalDataProperties.Provider(), NOW);
        assertAll(
            () -> assertTrue(unlimited.allowed()),
            () -> assertNull(unlimited.budgetId()),
            () -> assertFalse(unlimited.alertRequired())
        );
    }

    @Test
    @DisplayName("成本预算超限时拒绝调用并标记预算超限")
    void shouldDenyWhenCostBudgetExceeded() {
        RiskExternalBudgetMapper mapper = mock(RiskExternalBudgetMapper.class);
        RiskExternalBudget budget = budget(new BigDecimal("10.00"), new BigDecimal("9.50"));
        budget.setBudgetId(7L);
        budget.setUsedCount(3L);
        when(mapper.selectEffective(anyString(), anyString(), any(), anyString(), any())).thenReturn(budget);
        ExternalBudgetService service = new ExternalBudgetService(mapper);

        ExternalBudgetService.Reservation denied = service.reserve("BUREAU_CREDIT_REPORT", "CREDIT", 1L,
            new BigDecimal("1.00"), new RiskExternalDataProperties.Provider(), NOW);

        assertAll(
            () -> assertFalse(denied.allowed()),
            () -> assertEquals("COST_EXCEEDED", denied.reason()),
            () -> assertEquals("EXCEEDED", budget.getBudgetStatus())
        );
        verify(mapper, never()).tryConsume(any(), any(), any());
        verify(mapper).updateById(budget);
    }

    @Test
    @DisplayName("缓存响应加密存储、按有效期命中、凭证错误与过期均视为未命中并记录复用次数")
    void shouldEncryptCacheAndRecordReuse() {
        RiskExternalCacheMapper mapper = mock(RiskExternalCacheMapper.class);
        AtomicReference<RiskExternalCache> row = new AtomicReference<>();
        when(mapper.selectByCacheKey(anyString())).thenAnswer(inv -> row.get());
        when(mapper.insert(any(RiskExternalCache.class))).thenAnswer(inv -> {
            RiskExternalCache inserted = inv.getArgument(0);
            inserted.setCacheId(5L);
            row.set(inserted);
            return 1;
        });
        when(mapper.updateById(any(RiskExternalCache.class))).thenAnswer(inv -> {
            row.set(inv.getArgument(0));
            return 1;
        });
        ExternalCacheService service = new ExternalCacheService(mapper, jsonMapper);
        DataSourceResponse response = new DataSourceResponse(Map.of("score", 720),
            NOW.minus(Duration.ofMinutes(5)), NOW.minus(Duration.ofMinutes(1)), "hash", "uri", 200);

        service.store("cache-key", "BUREAU_CREDIT_REPORT", "CUSTOMER", "hash-1", "OFF-V1", response,
            new BigDecimal("1.25"), Duration.ofHours(24), API_KEY, NOW);

        RiskExternalCache stored = row.get();
        assertAll(
            () -> assertNotNull(stored),
            () -> assertEquals("SUCCESS", stored.getResponseStatus()),
            () -> assertFalse(stored.getResponseJson().contains("720"), "缓存响应不得明文存储"),
            () -> assertEquals(NOW.plus(Duration.ofHours(24)).atZone(ZoneOffset.UTC).toLocalDateTime(),
                stored.getExpireTime())
        );
        ExternalCacheService.CachedResponse hit = service.lookup("cache-key", API_KEY, NOW.plusSeconds(60));
        assertAll(
            () -> assertNotNull(hit),
            () -> assertEquals(Map.of("score", 720), hit.response().value()),
            () -> assertEquals(NOW.minus(Duration.ofMinutes(5)), hit.response().eventTime()),
            () -> assertNull(service.lookup("cache-key", "wrong-key-1", NOW)),
            () -> assertNull(service.lookup("cache-key", API_KEY, NOW.plus(Duration.ofHours(25)))),
            () -> assertEquals(0, service.reuseCount(stored.getRemark()))
        );
        assertEquals(1, service.recordReuse("cache-key"));
        assertEquals(2, service.recordReuse("cache-key"));
        assertEquals("reuseCount=2", row.get().getRemark());
    }

    @Test
    @DisplayName("同一决策多变量复用缓存只调用一次，新决策有效期内命中缓存并更新复用次数")
    void shouldReuseCacheAndRecordReuseCount() {
        CacheStore cacheStore = new CacheStore();
        BudgetStore budgetStore = new BudgetStore();
        AtomicInteger calls = new AtomicInteger();
        RiskExternalDataProperties properties = enabledProperties(10, BigDecimal.ZERO);
        ExternalDataVariableProvider provider = provider(properties, cacheStore, budgetStore, config -> request -> {
            calls.incrementAndGet();
            return rawResponse(Map.of("score", 720, "reportId", "rpt-1", "delinquencies", 1));
        });
        VariableDefinition score = definition("bureauScore", "NUMBER", "score");
        VariableDefinition delinquencies = definition("bureauDelinquencies", "NUMBER", "delinquencies");
        VariableResolutionContext context = context(NOW, "customer-1");

        VariableSnapshot scoreSnapshot = provider.fetch(score, context);
        VariableSnapshot delinquenciesSnapshot = provider.fetch(delinquencies, context);

        assertAll(
            () -> assertEquals(0, new BigDecimal("720").compareTo(decimal(scoreSnapshot.value()))),
            () -> assertEquals(0, new BigDecimal("1").compareTo(decimal(delinquenciesSnapshot.value()))),
            () -> assertEquals(1, calls.get()),
            () -> assertEquals(1L, budgetStore.row().getUsedCount()),
            () -> assertEquals(1, cacheStore.rows.size()),
            () -> assertEquals("reuseCount=1", cacheStore.rows.values().iterator().next().getRemark())
        );

        VariableResolutionContext laterDecision = context(NOW.plus(Duration.ofHours(2)), "customer-1");
        VariableSnapshot cachedAgain = provider.fetch(score, laterDecision);
        assertAll(
            () -> assertEquals(0, new BigDecimal("720").compareTo(decimal(cachedAgain.value()))),
            () -> assertEquals(1, calls.get()),
            () -> assertEquals(1L, budgetStore.row().getUsedCount()),
            () -> assertEquals("reuseCount=2", cacheStore.rows.values().iterator().next().getRemark())
        );
    }

    @Test
    @DisplayName("同一决策并发查询同一主体同一数据源只发起一次外部调用")
    void shouldDeduplicateConcurrentSameDecisionQueries() throws Exception {
        CacheStore cacheStore = new CacheStore();
        BudgetStore budgetStore = new BudgetStore();
        AtomicInteger calls = new AtomicInteger();
        RiskExternalDataProperties properties = enabledProperties(10, BigDecimal.ZERO);
        ExternalDataVariableProvider provider = provider(properties, cacheStore, budgetStore, config -> request -> {
            calls.incrementAndGet();
            Thread.sleep(150);
            return rawResponse(Map.of("score", 680, "reportId", "rpt-2"));
        });
        ExecutorService callers = Executors.newFixedThreadPool(2);
        try {
            VariableResolutionContext context = context(NOW, "customer-2");
            List<Future<VariableSnapshot>> futures = callers.invokeAll(List.of(
                () -> provider.fetch(definition("bureauScoreA", "NUMBER", "score"), context),
                () -> provider.fetch(definition("bureauScoreB", "NUMBER", "score"), context)));
            assertAll(
                () -> assertEquals(0, new BigDecimal("680").compareTo(decimal(futures.get(0).get().value()))),
                () -> assertEquals(0, new BigDecimal("680").compareTo(decimal(futures.get(1).get().value()))),
                () -> assertEquals(1, calls.get()),
                () -> assertEquals(1L, budgetStore.row().getUsedCount()),
                () -> assertEquals(1, cacheStore.rows.size())
            );
        } finally {
            callers.shutdownNow();
        }
    }

    @Test
    @DisplayName("预算达到配额上限后停止计费调用并按批准降级返回未调用原因与告警")
    void shouldStopCallingWhenBudgetExceededAndPublishAlert() {
        CacheStore cacheStore = new CacheStore();
        BudgetStore budgetStore = new BudgetStore();
        AtomicInteger calls = new AtomicInteger();
        RiskExternalDataProperties properties = enabledProperties(1, BigDecimal.ZERO);
        ExternalDataVariableProvider provider = provider(properties, cacheStore, budgetStore, config -> request -> {
            calls.incrementAndGet();
            return rawResponse(Map.of("score", 720, "reportId", "rpt-3"));
        });
        VariableDefinition definition = definition("bureauScore", "NUMBER", "score");

        VariableSnapshot first = provider.fetch(definition, context(NOW, "customer-3"));
        VariableSnapshot blocked = provider.fetch(definition, context(NOW, "customer-4"));

        assertAll(
            () -> assertEquals(MissingReason.NONE, first.missingReason()),
            () -> assertEquals(MissingReason.BUDGET_EXCEEDED, blocked.missingReason()),
            () -> assertNull(blocked.value()),
            () -> assertEquals(1, calls.get()),
            () -> assertEquals(1, logs.size()),
            () -> assertEquals(1L, budgetStore.row().getUsedCount()),
            () -> assertEquals("EXCEEDED", budgetStore.row().getBudgetStatus()),
            () -> assertTrue(alerts.stream().anyMatch(alert -> "BUDGET_EXCEEDED".equals(alert.anomalyCode()))),
            () -> assertTrue(alerts.stream().anyMatch(alert -> "BUDGET_REACHED".equals(alert.anomalyCode()))),
            () -> assertEquals(1, cacheStore.rows.size())
        );
    }

    private ExternalDataVariableProvider provider(RiskExternalDataProperties properties, CacheStore cacheStore,
                                                  BudgetStore budgetStore,
                                                  java.util.function.Function<RiskExternalDataProperties.Provider,
                                                      DataSourceClient> clientFactory) {
        BureauCreditReportAdapter adapter = new BureauCreditReportAdapter(jsonMapper, clientFactory);
        ExternalBudgetService budgetService = new ExternalBudgetService(budgetStore.mapper());
        ExternalCacheService cacheService = new ExternalCacheService(cacheStore.mapper(), jsonMapper);
        return new ExternalDataVariableProvider(properties, gateway, List.of(adapter), alerts::add, jsonMapper,
            budgetService, cacheService);
    }

    private RiskExternalDataProperties enabledProperties(long dailyQuota, BigDecimal dailyBudget) {
        RiskExternalDataProperties properties = new RiskExternalDataProperties();
        properties.setEnabled(true);
        properties.setSubjectCacheEnabled(true);
        RiskExternalDataProperties.Provider config = new RiskExternalDataProperties.Provider();
        config.setEnabled(true);
        config.setPurpose(PURPOSE);
        config.setBaseUrl("https://vendor.example.test");
        config.setApiKey(API_KEY);
        config.setRequestTimeout(Duration.ofMillis(500));
        config.setConnectTimeout(Duration.ofMillis(500));
        config.setFeeAmount(new BigDecimal("1.25"));
        config.setDailyQuota(dailyQuota);
        config.setDailyBudget(dailyBudget);
        config.setCacheTtl(Duration.ofHours(24));
        properties.getProviders().put("BUREAU", config);
        return properties;
    }

    private VariableDefinition definition(String code, String dataType, String sourceField) {
        return new VariableDefinition(code, dataType, com.folypay.risk.enums.VariableSource.EXTERNAL,
            "BUREAU", "V1", List.of(), null, null, sourceField);
    }

    private VariableResolutionContext context(Instant decisionTime, String customerId) {
        Map<String, VariableSnapshot> values = new LinkedHashMap<>();
        values.put("decisionId", VariableSnapshot.present(1001L, decisionTime, decisionTime));
        values.put("sceneCode", VariableSnapshot.present("CREDIT", decisionTime, decisionTime));
        values.put("productId", VariableSnapshot.present(1L, decisionTime, decisionTime));
        Map<String, Object> auth = new LinkedHashMap<>();
        auth.put("authorizationId", 9L);
        auth.put("purpose", PURPOSE);
        auth.put("scopes", SCOPES);
        auth.put("validFrom", NOW.minus(Duration.ofDays(1)));
        auth.put("expiresAt", NOW.plus(Duration.ofDays(1)));
        values.put("externalAuthorization", VariableSnapshot.present(auth, decisionTime, decisionTime));
        return new VariableResolutionContext(decisionTime, customerId, "OFF-V1", values);
    }

    private DataSourceResponse rawResponse(Map<String, Object> body) {
        return new DataSourceResponse(body, NOW.minus(Duration.ofMinutes(5)), NOW.minus(Duration.ofMinutes(1)),
            "response-hash", "oss://external/response", 200);
    }

    private RiskExternalBudget budget(BigDecimal costLimit, BigDecimal costAmount) {
        RiskExternalBudget budget = new RiskExternalBudget();
        budget.setDatasourceCode("BUREAU_CREDIT_REPORT");
        budget.setPeriodType("DAILY");
        budget.setBudgetDate(NOW.atZone(ZoneOffset.UTC).toLocalDate());
        budget.setSceneCode("CREDIT");
        budget.setProductId(1L);
        budget.setQuotaLimit(100L);
        budget.setUsedCount(0L);
        budget.setCostLimit(costLimit);
        budget.setCostAmount(costAmount);
        budget.setAlertThreshold(new BigDecimal("0.8"));
        budget.setBudgetStatus("ACTIVE");
        budget.setDelFlag("0");
        return budget;
    }

    private BigDecimal decimal(Object value) {
        return new BigDecimal(String.valueOf(value)).stripTrailingZeros();
    }

    private static final class CacheStore {
        private final Map<String, RiskExternalCache> rows = new ConcurrentHashMap<>();
        private final AtomicLong ids = new AtomicLong(0);

        RiskExternalCacheMapper mapper() {
            RiskExternalCacheMapper mapper = mock(RiskExternalCacheMapper.class);
            when(mapper.selectByCacheKey(anyString())).thenAnswer(inv -> rows.get(inv.getArgument(0, String.class)));
            when(mapper.insert(any(RiskExternalCache.class))).thenAnswer(inv -> {
                RiskExternalCache row = inv.getArgument(0);
                row.setCacheId(ids.incrementAndGet());
                rows.put(row.getCacheKey(), row);
                return 1;
            });
            when(mapper.updateById(any(RiskExternalCache.class))).thenAnswer(inv -> {
                RiskExternalCache row = inv.getArgument(0);
                rows.put(row.getCacheKey(), row);
                return 1;
            });
            return mapper;
        }
    }

    private static final class BudgetStore {
        private final AtomicReference<RiskExternalBudget> row = new AtomicReference<>();
        private final AtomicLong ids = new AtomicLong(0);

        RiskExternalBudget row() {
            return row.get();
        }

        RiskExternalBudgetMapper mapper() {
            RiskExternalBudgetMapper mapper = mock(RiskExternalBudgetMapper.class);
            when(mapper.selectEffective(anyString(), anyString(), any(), anyString(), any()))
                .thenAnswer(inv -> row.get());
            when(mapper.insert(any(RiskExternalBudget.class))).thenAnswer(inv -> {
                RiskExternalBudget budget = inv.getArgument(0);
                budget.setBudgetId(ids.incrementAndGet());
                row.set(budget);
                return 1;
            });
            when(mapper.tryConsume(any(), any(), any())).thenAnswer(inv -> {
                RiskExternalBudget budget = row.get();
                BigDecimal fee = inv.getArgument(1);
                if (budget == null || "EXCEEDED".equals(budget.getBudgetStatus())) {
                    return 0;
                }
                if (budget.getQuotaLimit() > 0 && budget.getUsedCount() >= budget.getQuotaLimit()) {
                    return 0;
                }
                if (budget.getCostLimit().signum() > 0
                    && budget.getCostAmount().add(fee).compareTo(budget.getCostLimit()) > 0) {
                    return 0;
                }
                budget.setUsedCount(budget.getUsedCount() + 1);
                budget.setCostAmount(budget.getCostAmount().add(fee));
                boolean quotaReached = budget.getQuotaLimit() > 0
                    && budget.getUsedCount() >= budget.getQuotaLimit();
                boolean costReached = budget.getCostLimit().signum() > 0
                    && budget.getCostAmount().compareTo(budget.getCostLimit()) >= 0;
                boolean thresholdReached = budget.getQuotaLimit() > 0
                    && BigDecimal.valueOf(budget.getUsedCount())
                    .divide(BigDecimal.valueOf(budget.getQuotaLimit()), 6, RoundingMode.HALF_UP)
                    .compareTo(budget.getAlertThreshold()) >= 0;
                budget.setBudgetStatus(quotaReached || costReached ? "EXCEEDED"
                    : thresholdReached ? "THROTTLED" : "ACTIVE");
                return 1;
            });
            when(mapper.updateById(any(RiskExternalBudget.class))).thenAnswer(inv -> {
                row.set(inv.getArgument(0));
                return 1;
            });
            when(mapper.release(any(), any(), any())).thenAnswer(inv -> {
                RiskExternalBudget budget = row.get();
                if (budget == null) {
                    return 0;
                }
                budget.setUsedCount(Math.max(0, budget.getUsedCount() - 1));
                return 1;
            });
            return mapper;
        }
    }
}
