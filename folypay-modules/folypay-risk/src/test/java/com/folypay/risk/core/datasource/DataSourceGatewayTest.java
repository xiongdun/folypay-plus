package com.folypay.risk.core.datasource;

import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskDatasourceLog;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class DataSourceGatewayTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");
    private static final DataSourceAuthorization AUTHORIZATION = new DataSourceAuthorization(9L, "CREDIT_RISK",
        Set.of("BUREAU_SCORE", "BASIC"), NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(1)));

    private final List<RiskDatasourceLog> logs = new ArrayList<>();
    private ExecutorService executor;
    private DataSourceGateway gateway;

    @BeforeEach
    void setUp() {
        executor = Executors.newVirtualThreadPerTaskExecutor();
        gateway = new DataSourceGateway(logs::add, executor, Clock.fixed(NOW, ZoneOffset.UTC), 1,
            Duration.ofMinutes(1));
    }

    @AfterEach
    void tearDown() {
        gateway.close();
    }

    @Test
    void missingOrInsufficientAuthorizationNeverCallsProviderAndProducesNoFee() {
        AtomicInteger calls = new AtomicInteger();
        DataSourceClient client = request -> {
            calls.incrementAndGet();
            return response(BigDecimal.ONE);
        };

        DataSourceExternalVariableProvider provider = new DataSourceExternalVariableProvider(gateway, client,
            (variable, ignored) -> request(null, Duration.ofMillis(100)));
        VariableSnapshot missing = provider.fetch(
            VariableDefinition.basic("bureauScore", "NUMBER", VariableSource.EXTERNAL, "bureau", "v1"),
            new VariableResolutionContext(NOW, "customer-1", "offline-v1", Map.of()));
        DataSourceAuthorization wrongScope = new DataSourceAuthorization(10L, "CREDIT_RISK", Set.of("BASIC"),
            NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(1)));
        DataSourceCallResult insufficient = gateway.invoke(request(wrongScope, Duration.ofMillis(100)), client);

        assertEquals(MissingReason.NO_AUTH, missing.missingReason());
        assertEquals(DataSourceResponseStatus.BLOCKED, insufficient.status());
        assertEquals(0, calls.get());
        assertEquals(List.of("MISSING", "INSUFFICIENT"), logs.stream().map(RiskDatasourceLog::getAuthStatus).toList());
        assertTrue(logs.stream().allMatch(log -> DataSourceResponseStatus.BLOCKED.name().equals(log.getResponseStatus())));
        assertTrue(logs.stream().allMatch(log -> "N".equals(log.getCalledFlag())));
        assertTrue(logs.stream().allMatch(log -> BigDecimal.ZERO.compareTo(log.getFeeAmount()) == 0));
    }

    @Test
    void timeoutIsLoggedWithActualFeeAndBecomesMissingDataRatherThanRiskRejection() {
        DataSourceExternalVariableProvider provider = new DataSourceExternalVariableProvider(gateway, ignored -> {
            Thread.sleep(5_000);
            return response(BigDecimal.ONE);
        }, (variable, ignored) -> request(AUTHORIZATION, Duration.ofMillis(20)));
        VariableSnapshot snapshot = provider.fetch(
            VariableDefinition.basic("bureauScore", "NUMBER", VariableSource.EXTERNAL, "bureau", "v1"),
            new VariableResolutionContext(NOW, "customer-1", "offline-v1", Map.of()));

        assertEquals(MissingReason.TIMEOUT, snapshot.missingReason());
        assertEquals(1, logs.size());
        RiskDatasourceLog log = logs.getFirst();
        assertEquals(DataSourceResponseStatus.TIMEOUT.name(), log.getResponseStatus());
        assertEquals("Y", log.getCalledFlag());
        assertEquals(0, new BigDecimal("1.25").compareTo(log.getFeeAmount()));
        assertEquals("DATA_SOURCE_TIMEOUT", log.getDegradeCode());
        assertNotNull(log.getStartTime());
        assertNotNull(log.getEndTime());
        assertNotNull(log.getCostTime());
        assertEquals("request-hash", log.getRequestHash());
        assertEquals("{\"customer\":\"masked\"}", log.getRequestSummary());
    }

    @Test
    void providerFailureBecomesFetchErrorInsteadOfBusinessRejection() {
        DataSourceExternalVariableProvider provider = new DataSourceExternalVariableProvider(gateway, request -> {
            throw new IllegalStateException("provider unavailable");
        }, (variable, ignored) -> request(AUTHORIZATION, Duration.ofMillis(100)));

        VariableSnapshot snapshot = provider.fetch(
            VariableDefinition.basic("bureauScore", "NUMBER", VariableSource.EXTERNAL, "bureau", "v1"),
            new VariableResolutionContext(NOW, "customer-1", "offline-v1", Map.of()));

        assertEquals(MissingReason.FETCH_ERROR, snapshot.missingReason());
        assertNull(snapshot.value());
        assertEquals(DataSourceResponseStatus.FAIL.name(), logs.getFirst().getResponseStatus());
    }

    @Test
    void failuresOpenCircuitWithoutFurtherProviderCallsAndSuccessKeepsCompleteEvidence() {
        AtomicInteger calls = new AtomicInteger();
        DataSourceClient failing = request -> {
            calls.incrementAndGet();
            throw new IllegalStateException("provider unavailable");
        };
        DataSourceCallResult failed = gateway.invoke(request(AUTHORIZATION, Duration.ofMillis(100)), failing);
        DataSourceCallResult open = gateway.invoke(request(AUTHORIZATION, Duration.ofMillis(100)), failing);

        assertEquals(DataSourceResponseStatus.FAIL, failed.status());
        assertEquals(DataSourceResponseStatus.CIRCUIT_OPEN, open.status());
        assertEquals(1, calls.get());
        assertFalse(open.called());
        assertEquals(BigDecimal.ZERO, open.callLog().getFeeAmount());
    }

    @Test
    void successKeepsCompleteEvidenceAndActualCallFee() {
        DataSourceCallResult success = gateway.invoke(request(AUTHORIZATION, Duration.ofMillis(100)),
            ignored -> response(new BigDecimal("720")));
        assertTrue(success.successful());
        assertEquals("Y", success.callLog().getCalledFlag());
        assertEquals("response-hash", success.callLog().getResponseHash());
        assertEquals(NOW.minus(Duration.ofMinutes(5)).toString(),
            success.callLog().getDataEventTime().toInstant(ZoneOffset.UTC).toString());
        assertEquals(0, new BigDecimal("1.25").compareTo(success.callLog().getFeeAmount()));
        assertEquals(0L, success.callLog().getCostTime());
        assertEquals("{\"customer\":\"masked\"}", success.callLog().getRequestSummary());
    }

    @Test
    void adapterRejectsFutureAvailableDataAndPreservesNormalZero() {
        VariableDefinition definition = VariableDefinition.basic("bureauScore", "NUMBER", VariableSource.EXTERNAL,
            "bureau", "v1");
        VariableResolutionContext context = new VariableResolutionContext(NOW, "customer-1", "offline-v1", Map.of());
        DataSourceExternalVariableProvider futureProvider = new DataSourceExternalVariableProvider(gateway,
            ignored -> new DataSourceResponse(BigDecimal.TEN, NOW.minus(Duration.ofMinutes(5)), NOW.plusSeconds(1),
                "hash", "uri", 200), (variable, ignored) -> request(AUTHORIZATION, Duration.ofMillis(100)));
        VariableSnapshot future = futureProvider.fetch(definition, context);
        assertEquals(MissingReason.FETCH_ERROR, future.missingReason());

        DataSourceExternalVariableProvider zeroProvider = new DataSourceExternalVariableProvider(gateway,
            ignored -> response(BigDecimal.ZERO), (variable, ignored) -> request(AUTHORIZATION, Duration.ofMillis(100)));
        VariableSnapshot zero = zeroProvider.fetch(definition, context);
        assertEquals(BigDecimal.ZERO, zero.value());
        assertEquals(MissingReason.NONE, zero.missingReason());
    }

    @Test
    void springCreatesGatewayWithRecorderAndWithoutOptionalMetrics() {
        new ApplicationContextRunner()
            .withUserConfiguration(DataSourceGateway.class)
            .withBean(DataSourceCallRecorder.class, () -> logs::add)
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context).hasSingleBean(DataSourceGateway.class);
            });
    }

    private static DataSourceResponse response(Object value) {
        return new DataSourceResponse(value, NOW.minus(Duration.ofMinutes(5)), NOW.minus(Duration.ofMinutes(1)),
            "response-hash", "oss://response", 200);
    }

    private static DataSourceCallRequest request(DataSourceAuthorization authorization, Duration timeout) {
        return new DataSourceCallRequest("request-1", 100L, 200L, "bureau", "provider", 0,
            "CREDIT_RISK", Set.of("BUREAU_SCORE"), "request-hash", "{\"customer\":\"masked\"}",
            timeout, new BigDecimal("1.25"), "MXN", authorization);
    }
}
