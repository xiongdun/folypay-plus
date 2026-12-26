package com.folypay.risk.core.datasource;

import com.folypay.risk.domain.RiskDatasourceLog;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 数据源统一入口，在供应商适配器之前执行授权和熔断，并强制约束调用时间预算。
 */
@Component
public class DataSourceGateway implements AutoCloseable {

    private static final int DEFAULT_FAILURE_THRESHOLD = 3;
    private static final Duration DEFAULT_OPEN_DURATION = Duration.ofSeconds(30);
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final DataSourceCallRecorder callRecorder;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;
    private final ExecutorService executor;
    private final Clock clock;
    private final int failureThreshold;
    private final Duration openDuration;
    private final Map<CircuitKey, CircuitState> circuits = new ConcurrentHashMap<>();

    @Autowired
    public DataSourceGateway(DataSourceCallRecorder callRecorder) {
        this(callRecorder, Executors.newVirtualThreadPerTaskExecutor(), Clock.systemUTC(),
            DEFAULT_FAILURE_THRESHOLD, DEFAULT_OPEN_DURATION);
    }

    public DataSourceGateway(DataSourceCallRecorder callRecorder, ExecutorService executor, Clock clock,
                             int failureThreshold, Duration openDuration) {
        this.callRecorder = Objects.requireNonNull(callRecorder, "数据源调用日志记录器不能为空");
        this.executor = Objects.requireNonNull(executor, "数据源调用执行器不能为空");
        this.clock = Objects.requireNonNull(clock, "数据源时钟不能为空");
        if (failureThreshold <= 0 || openDuration == null || openDuration.isNegative()) {
            throw new IllegalArgumentException("熔断失败阈值必须为正数，开放时间不能为负数");
        }
        this.failureThreshold = failureThreshold;
        this.openDuration = openDuration;
    }

    /**
     * 执行一次数据源调用。无授权和熔断不会提交供应商任务，实际调用才记录费用。
     */
    public DataSourceCallResult invoke(DataSourceCallRequest request, DataSourceClient client) {
        Objects.requireNonNull(request, "数据源调用请求不能为空");
        Objects.requireNonNull(client, "数据源客户端不能为空");
        Instant start = clock.instant();
        String authStatus = authorize(request, start);
        if (!"AUTHORIZED".equals(authStatus)) {
            return complete(request, start, authStatus, DataSourceResponseStatus.BLOCKED, false, null,
                "AUTH_REQUIRED", "缺少有效授权目的或数据范围", BigDecimal.ZERO);
        }
        CircuitKey circuitKey = new CircuitKey(request.providerCode(), request.dataSourceCode());
        if (!beforeCall(circuitKey, start)) {
            return complete(request, start, authStatus, DataSourceResponseStatus.CIRCUIT_OPEN, false, null,
                "DATA_SOURCE_CIRCUIT_OPEN", "数据源熔断中，本次未发起外部查询", BigDecimal.ZERO);
        }

        DataSourceResponse response = null;
        DataSourceResponseStatus status;
        String errorCode = "";
        String degradeReason = "";
        Future<DataSourceResponse> future = executor.submit(() -> client.fetch(request));
        try {
            response = future.get(request.timeout().toNanos(), TimeUnit.NANOSECONDS);
            if (response == null) {
                status = DataSourceResponseStatus.FAIL;
                errorCode = "EMPTY_RESPONSE";
                degradeReason = "数据源返回空响应";
            } else {
                status = DataSourceResponseStatus.SUCCESS;
            }
        } catch (TimeoutException exception) {
            future.cancel(true);
            status = DataSourceResponseStatus.TIMEOUT;
            errorCode = "DATA_SOURCE_TIMEOUT";
            degradeReason = "外部数据源超过批准时间预算";
        } catch (InterruptedException exception) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            status = DataSourceResponseStatus.FAIL;
            errorCode = "DATA_SOURCE_INTERRUPTED";
            degradeReason = "数据源调用线程被中断";
        } catch (ExecutionException exception) {
            status = DataSourceResponseStatus.FAIL;
            Throwable cause = exception.getCause();
            if (cause instanceof DataSourceResponseAnomalyException anomaly) {
                errorCode = anomaly.getCode();
                degradeReason = anomaly.getMessage();
            } else {
                errorCode = "DATA_SOURCE_ERROR";
                degradeReason = "外部数据源调用异常: "
                    + (cause == null ? exception.getClass().getSimpleName() : cause.getClass().getSimpleName());
            }
        } catch (DataSourceResponseAnomalyException exception) {
            status = DataSourceResponseStatus.FAIL;
            errorCode = exception.getCode();
            degradeReason = exception.getMessage();
        } catch (RuntimeException exception) {
            future.cancel(true);
            status = DataSourceResponseStatus.FAIL;
            errorCode = "DATA_SOURCE_ERROR";
            degradeReason = "数据源调用执行异常: " + exception.getClass().getSimpleName();
        }
        afterCall(circuitKey, status == DataSourceResponseStatus.SUCCESS, clock.instant());
        return complete(request, start, authStatus, status, true, response, errorCode, degradeReason,
            request.feeAmount());
    }

    private String authorize(DataSourceCallRequest request, Instant now) {
        DataSourceAuthorization authorization = request.authorization();
        if (authorization == null) {
            return "MISSING";
        }
        if (authorization.expiresAt() != null && !now.isBefore(authorization.expiresAt())
            || authorization.validFrom() != null && now.isBefore(authorization.validFrom())) {
            return authorization.expiresAt() != null && !now.isBefore(authorization.expiresAt())
                ? "EXPIRED" : "MISSING";
        }
        if (!request.purpose().equals(authorization.purpose())
            || !authorization.scopes().containsAll(request.requiredScopes())) {
            return "INSUFFICIENT";
        }
        return "AUTHORIZED";
    }

    private boolean beforeCall(CircuitKey key, Instant now) {
        CircuitState state = circuits.computeIfAbsent(key, ignored -> new CircuitState());
        synchronized (state) {
            if (state.openUntil == null || !now.isBefore(state.openUntil)) {
                if (state.openUntil != null) {
                    if (state.halfOpenInFlight) {
                        return false;
                    }
                    state.halfOpenInFlight = true;
                }
                return true;
            }
            return false;
        }
    }

    private void afterCall(CircuitKey key, boolean success, Instant now) {
        CircuitState state = circuits.computeIfAbsent(key, ignored -> new CircuitState());
        synchronized (state) {
            state.halfOpenInFlight = false;
            if (success) {
                state.consecutiveFailures = 0;
                state.openUntil = null;
                return;
            }
            state.consecutiveFailures++;
            if (state.consecutiveFailures >= failureThreshold || state.openUntil != null) {
                state.openUntil = now.plus(openDuration);
            }
        }
    }

    private DataSourceCallResult complete(DataSourceCallRequest request, Instant start, String authStatus,
                                          DataSourceResponseStatus status, boolean called,
                                          DataSourceResponse response, String errorCode, String degradeReason,
                                          java.math.BigDecimal feeAmount) {
        Instant end = clock.instant();
        RiskDatasourceLog log = new RiskDatasourceLog();
        log.setDecisionId(request.decisionId());
        log.setFeatureId(request.featureId());
        log.setDatasourceCode(request.dataSourceCode());
        log.setProviderCode(request.providerCode());
        log.setDatasourceRequestId(request.requestId());
        log.setAttemptNo(request.attemptNo());
        log.setAuthId(request.authorization() == null ? null : request.authorization().authorizationId());
        log.setAuthPurpose(request.purpose());
        log.setAuthScope(request.authorization() == null ? "[]"
            : JSON_MAPPER.writeValueAsString(request.authorization().scopes()));
        log.setAuthStatus(authStatus);
        log.setCalledFlag(called ? "Y" : "N");
        log.setRequestHash(request.requestHash());
        log.setRequestSummary(request.requestSummary());
        log.setResponseStatus(status.name());
        log.setDegradeCode(status == DataSourceResponseStatus.SUCCESS ? "" : errorCode);
        log.setDegradeReason(degradeReason);
        log.setErrorCode(errorCode);
        log.setErrorMsg(degradeReason);
        log.setFeeAmount(called ? feeAmount : BigDecimal.ZERO);
        log.setCurrency(request.currency());
        log.setStartTime(localDateTime(start));
        log.setEndTime(localDateTime(end));
        log.setCostTime(Duration.between(start, end).toMillis());
        log.setDelFlag("0");
        if (response != null) {
            log.setDataEventTime(localDateTime(response.eventTime()));
            log.setDataAvailableTime(localDateTime(response.availableTime()));
            log.setResponseHash(response.responseHash());
            log.setResponseUri(response.responseUri());
            log.setHttpStatus(response.httpStatus());
        } else {
            log.setResponseHash("");
            log.setResponseUri("");
        }
        callRecorder.record(log);
        if (operationalMetrics != null) {
            operationalMetrics.recordDataSource(request.providerCode(), request.dataSourceCode(), status.name(),
                Duration.between(start, end).toNanos());
        }
        return new DataSourceCallResult(status, called, response, log);
    }

    private static LocalDateTime localDateTime(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    @Override
    @PreDestroy
    public void close() {
        executor.shutdownNow();
    }

    private record CircuitKey(String providerCode, String dataSourceCode) {
    }

    private static final class CircuitState {
        private int consecutiveFailures;
        private Instant openUntil;
        private boolean halfOpenInFlight;
    }
}
