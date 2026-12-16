package com.folypay.risk.core.variable;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.redis.utils.RedisUtils;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelExecutor;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.redisson.api.RedissonClient;
import org.springframework.context.support.StaticApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

class VariableResolutionEngineTest {

    private static final Instant EVENT_TIME = Instant.parse("2026-12-14T10:00:00Z");
    private static final Instant AVAILABLE_TIME = Instant.parse("2026-12-14T10:05:00Z");
    private static final Instant DECISION_TIME = Instant.parse("2026-12-14T11:00:00Z");

    @BeforeAll
    static void initializeRedisUtils() {
        StaticApplicationContext applicationContext = new StaticApplicationContext();
        applicationContext.getBeanFactory().registerSingleton("redissonClient", mock(RedissonClient.class));
        applicationContext.refresh();
        new SpringUtil().setApplicationContext(applicationContext);
    }

    @Test
    void resolvesAllSixSourcesWithCompleteMetadataAndDependencyOrder() {
        VariableDefinition context = VariableDefinition.basic("income", "NUMBER", VariableSource.CONTEXT,
            "creditSnapshot", "context-v1");
        VariableDefinition derived = VariableDefinition.derived("incomeWithBonus", "NUMBER", "derived-v2",
            List.of("income"), new DerivedExpression.Binary(DerivedExpression.Operator.ADD,
                new DerivedExpression.Reference("income"), new DerivedExpression.Constant(new BigDecimal("5.5"))));
        VariableDefinition external = VariableDefinition.basic("bureauScore", "INTEGER", VariableSource.EXTERNAL,
            "bureau", "bureau-v3");
        VariableDefinition redis = VariableDefinition.basic("recentApplications", "INTEGER", VariableSource.REDIS,
            "application-count", "redis-v4");
        VariableDefinition offline = VariableDefinition.basic("historicApplications", "INTEGER",
            VariableSource.OFFLINE, "offline-feature", "offline-v5");
        ModelMetadata metadata = new ModelMetadata("applicationScore", "TEST", "model-v6", "set", "set-v1",
            "hash", true);
        ModelExecutor executor = new ModelExecutor() {
            @Override
            public String supportedModelType() {
                return "TEST";
            }

            @Override
            public ModelExecutionResult execute(com.folypay.risk.core.model.ModelExecutionRequest request) {
                assertEquals(new BigDecimal("15.5"), request.inputs().get("incomeWithBonus"));
                return new ModelExecutionResult(metadata, new BigDecimal("680.00"), "LOW", List.of(), List.of());
            }
        };
        VariableDefinition model = VariableDefinition.model("modelScore", "NUMBER", "model-v6",
            List.of("incomeWithBonus"), new ModelVariableDefinition(metadata, "fixed-artifact", "SCORE"));
        VariableResolutionContext resolutionContext = new VariableResolutionContext(DECISION_TIME, "customer-1",
            "offline-20261214", Map.of("income", VariableSnapshot.present(new BigDecimal("10"), EVENT_TIME,
                AVAILABLE_TIME)));
        RedisVariableResolver redisResolver = new RedisVariableResolver();
        List<VariableResolver> resolvers = List.of(new ContextVariableResolver(), new DerivedVariableResolver(),
            new ExternalVariableResolver((definition, ignored) -> VariableSnapshot.present(720, EVENT_TIME,
                AVAILABLE_TIME)), redisResolver,
            new OfflineVariableResolver((code, version, subject, dataVersion) -> {
                assertEquals("offline-v5", version);
                assertEquals("offline-20261214", dataVersion);
                return VariableSnapshot.present(2L, EVENT_TIME, AVAILABLE_TIME);
            }), new ModelVariableResolver(List.of(executor)));
        VariableResolutionEngine engine = new VariableResolutionEngine(resolvers);

        try (MockedStatic<RedisUtils> redisUtils = mockStatic(RedisUtils.class)) {
            redisUtils.when(() -> RedisUtils.getCacheObject(
                "risk:variable:offline-20261214:application-count:customer-1"))
                .thenReturn(VariableSnapshot.present(0L, EVENT_TIME, AVAILABLE_TIME));
            VariableResolutionResult result = engine.resolve(
                List.of(model, redis, derived, external, context, offline), resolutionContext);

            assertEquals(List.of("recentApplications", "bureauScore", "income", "historicApplications",
                "incomeWithBonus", "modelScore"), result.executionOrder());
            assertEquals(6, result.values().size());
            assertComplete(result.values().get("income"), VariableSource.CONTEXT, "NUMBER", "context-v1");
            assertComplete(result.values().get("incomeWithBonus"), VariableSource.DERIVED, "NUMBER", "derived-v2");
            assertComplete(result.values().get("bureauScore"), VariableSource.EXTERNAL, "INTEGER", "bureau-v3");
            assertComplete(result.values().get("recentApplications"), VariableSource.REDIS, "INTEGER", "redis-v4");
            assertComplete(result.values().get("historicApplications"), VariableSource.OFFLINE, "INTEGER", "offline-v5");
            assertComplete(result.values().get("modelScore"), VariableSource.MODEL, "NUMBER", "model-v6");
            assertEquals(0L, result.values().get("recentApplications").value());
            assertEquals(MissingReason.NONE, result.values().get("recentApplications").missingReason());
            assertEquals(new BigDecimal("15.5"), result.values().get("incomeWithBonus").value());
            assertEquals(new BigDecimal("680.00"), result.values().get("modelScore").value());
        }
    }

    @Test
    void preservesMissingReasonAndRejectsUnknownOrCyclicDependencies() {
        VariableDefinition context = VariableDefinition.basic("notCollected", "STRING", VariableSource.CONTEXT,
            "request", "v1");
        VariableResolutionContext resolutionContext = new VariableResolutionContext(DECISION_TIME, "customer-1",
            "v1", Map.of());
        VariableResolutionEngine engine = new VariableResolutionEngine(List.of(new ContextVariableResolver()));
        ResolvedVariable missing = engine.resolve(List.of(context), resolutionContext).values().get("notCollected");
        assertTrue(missing.missing());
        assertEquals(MissingReason.NOT_COLLECTED, missing.missingReason());
        assertEquals("v1", missing.calculationVersion());

        VariableDefinition unknown = VariableDefinition.derived("unknown", "NUMBER", "v1", List.of("absent"),
            new DerivedExpression.Reference("absent"));
        assertThrows(VariableResolutionException.class, () -> engine.resolve(List.of(unknown), resolutionContext));

        VariableDefinition left = VariableDefinition.derived("left", "NUMBER", "v1", List.of("right"),
            new DerivedExpression.Reference("right"));
        VariableDefinition right = VariableDefinition.derived("right", "NUMBER", "v1", List.of("left"),
            new DerivedExpression.Reference("left"));
        assertThrows(VariableDependencyException.class, () -> engine.resolve(List.of(left, right), resolutionContext));
    }

    private static void assertComplete(ResolvedVariable variable, VariableSource source, String type, String version) {
        assertEquals(source, variable.source());
        assertEquals(type, variable.dataType());
        assertEquals(version, variable.calculationVersion());
        assertNotNull(variable.eventTime());
        assertNotNull(variable.availableTime());
        assertEquals(MissingReason.NONE, variable.missingReason());
    }
}
