package com.folypay.risk.core.datasource;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.config.properties.RiskExternalDataProperties;
import com.folypay.risk.core.variable.ExternalVariableProvider;
import com.folypay.risk.core.variable.SubjectKeyResolver;
import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableResolutionException;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.service.ExternalBudgetService;
import com.folypay.risk.service.ExternalCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 生产外部变量提供者：按变量来源编码路由到首批受控适配器，统一经过授权目的、预算配额、主体缓存、
 * 同决策去重、超时、熔断、字段契约和异常告警。
 */
@Slf4j
@Component
public class ExternalDataVariableProvider implements ExternalVariableProvider {

    private final RiskExternalDataProperties properties;
    private final DataSourceGateway gateway;
    private final ExternalDataAlertPublisher alertPublisher;
    private final JsonMapper jsonMapper;
    private final ExternalBudgetService budgetService;
    private final ExternalCacheService cacheService;
    private final Map<String, ExternalDataQueryAdapter> adapters = new LinkedHashMap<>();
    private final ConcurrentHashMap<String, CompletableFuture<FetchOutcome>> inFlight = new ConcurrentHashMap<>();

    public ExternalDataVariableProvider(RiskExternalDataProperties properties, DataSourceGateway gateway,
                                        List<ExternalDataQueryAdapter> adapterList,
                                        ExternalDataAlertPublisher alertPublisher, JsonMapper jsonMapper,
                                        ExternalBudgetService budgetService, ExternalCacheService cacheService) {
        this.properties = properties;
        this.gateway = gateway;
        this.alertPublisher = alertPublisher;
        this.jsonMapper = jsonMapper;
        this.budgetService = budgetService;
        this.cacheService = cacheService;
        for (ExternalDataQueryAdapter adapter : adapterList) {
            adapters.put(adapter.dataSourceCode().toUpperCase(Locale.ROOT), adapter);
            for (String alias : adapter.aliases()) {
                adapters.put(alias.toUpperCase(Locale.ROOT), adapter);
            }
        }
    }

    @Override
    public VariableSnapshot fetch(VariableDefinition definition, VariableResolutionContext context) {
        if (!properties.isEnabled()) {
            return VariableSnapshot.missing(MissingReason.NOT_COLLECTED);
        }
        ExternalDataQueryAdapter adapter = adapters.get(
            StringUtils.blankToDefault(definition.sourceCode(), "").toUpperCase(Locale.ROOT));
        if (adapter == null) {
            throw new VariableResolutionException("未配置外部数据源适配器: " + definition.sourceCode(),
                MissingReason.NOT_APPLICABLE);
        }
        ProviderConfig providerConfig = resolveProvider(adapter, definition.sourceCode());
        if (providerConfig == null || !providerConfig.config().isEnabled()) {
            return VariableSnapshot.missing(MissingReason.NOT_COLLECTED);
        }
        RiskExternalDataProperties.Provider config = providerConfig.config();
        if (config.isMockEnabled()) {
            try {
                DataSourceResponse response = adapter.rawClient(config).fetch(null);
                Object mapped = adapter.validateAndMap(definition, response.value());
                Instant available = context.decisionTime();
                return VariableSnapshot.present(mapped, available, available);
            } catch (Exception exception) {
                return VariableSnapshot.missing(MissingReason.FETCH_ERROR);
            }
        }
        if (StringUtils.isBlank(config.getPurpose())) {
            return VariableSnapshot.missing(MissingReason.NO_AUTH);
        }
        Set<String> requiredScopes = config.getRequiredScopes() == null || config.getRequiredScopes().isEmpty()
            ? adapter.defaultRequiredScopes() : Set.copyOf(config.getRequiredScopes());
        Set<String> authAliases = new LinkedHashSet<>(adapter.aliases());
        authAliases.addAll(providerConfig.aliases());
        DataSourceAuthorization authorization = ExternalAuthorizationResolver.resolve(
            rawContextValues(context), adapter.dataSourceCode(), authAliases);
        DataSourceCallRequest request = buildRequest(definition, context, adapter, config, requiredScopes,
            authorization);
        Instant now = context.decisionTime();
        if (!authorizationUsable(authorization, config.getPurpose(), requiredScopes, now)) {
            DataSourceCallResult blocked = gateway.invoke(request, rawValidatingClient(definition, adapter, config));
            return handleGatewayResult(definition, adapter, context, request, blocked);
        }

        SubjectKeyResolver.SubjectKey subject = SubjectKeyResolver.resolve(context.subjectKey());
        String dataVersion = StringUtils.blankToDefault(context.dataVersion(), "");
        String cacheKey = cacheKey(adapter.dataSourceCode(), subject.type(), subject.hash(), dataVersion);
        boolean cacheEnabled = cacheEnabled(config);
        if (cacheEnabled) {
            ExternalCacheService.CachedResponse cached = safeLookupCache(cacheKey, config.getApiKey(), now);
            if (cached != null) {
                safeRecordReuse(cacheKey);
                return mapRawResponse(definition, adapter, context, cached.response());
            }
        }

        CompletableFuture<FetchOutcome> mine = new CompletableFuture<>();
        CompletableFuture<FetchOutcome> existing = inFlight.putIfAbsent(cacheKey, mine);
        if (existing != null) {
            FetchOutcome shared = await(existing);
            if (shared.denied()) {
                return VariableSnapshot.missing(MissingReason.BUDGET_EXCEEDED);
            }
            if (shared.result().successful() && cacheEnabled) {
                safeRecordReuse(cacheKey);
            }
            return handleGatewayResult(definition, adapter, context, request, shared.result());
        }
        FetchOutcome outcome;
        try {
            outcome = leaderFetch(definition, context, adapter, config, request, cacheKey, subject, dataVersion,
                cacheEnabled, now);
            mine.complete(outcome);
        } catch (RuntimeException exception) {
            mine.completeExceptionally(exception);
            throw exception;
        } finally {
            inFlight.remove(cacheKey, mine);
        }
        if (outcome.denied()) {
            return VariableSnapshot.missing(MissingReason.BUDGET_EXCEEDED);
        }
        return handleGatewayResult(definition, adapter, context, request, outcome.result());
    }

    private FetchOutcome leaderFetch(VariableDefinition definition, VariableResolutionContext context,
                                     ExternalDataQueryAdapter adapter, RiskExternalDataProperties.Provider config,
                                     DataSourceCallRequest request, String cacheKey,
                                     SubjectKeyResolver.SubjectKey subject, String dataVersion,
                                     boolean cacheEnabled, Instant now) {
        ExternalBudgetService.Reservation reservation = budgetService.reserve(adapter.dataSourceCode(),
            sceneCode(context), productId(context), request.feeAmount(), config, now);
        if (reservation != null && !reservation.allowed()) {
            publishAlert(new ExternalDataAlert(adapter.dataSourceCode(), adapter.providerCode(),
                definition.variableCode(), "BUDGET_EXCEEDED", reservation.reason(), request.decisionId(), now));
            return FetchOutcome.deniedOutcome();
        }
        if (reservation != null && reservation.alertRequired()) {
            publishAlert(new ExternalDataAlert(adapter.dataSourceCode(), adapter.providerCode(),
                definition.variableCode(), reservation.reason(),
                "budgetStatus=" + reservation.budgetStatus() + ",throttled=" + reservation.throttled(),
                request.decisionId(), now));
        }
        DataSourceCallResult result;
        try {
            result = gateway.invoke(request, rawValidatingClient(definition, adapter, config));
        } catch (RuntimeException exception) {
            budgetService.release(reservation, now);
            throw exception;
        }
        if (!result.called()) {
            budgetService.release(reservation, now);
        }
        if (result.successful() && cacheEnabled) {
            try {
                cacheService.store(cacheKey, adapter.dataSourceCode(), subject.type(), subject.hash(),
                    dataVersion, result.response(), result.callLog().getFeeAmount(), config.getCacheTtl(),
                    config.getApiKey(), now);
            } catch (RuntimeException exception) {
                log.warn("外部数据缓存写入失败 dataSource={} variable={}", adapter.dataSourceCode(),
                    definition.variableCode());
            }
        }
        return FetchOutcome.successOutcome(result);
    }

    private DataSourceClient rawValidatingClient(VariableDefinition definition, ExternalDataQueryAdapter adapter,
                                                 RiskExternalDataProperties.Provider config) {
        DataSourceClient rawClient = adapter.rawClient(config);
        return callRequest -> {
            DataSourceResponse raw = rawClient.fetch(callRequest);
            if (raw == null) {
                throw new DataSourceResponseAnomalyException("EXTERNAL_RESPONSE_SCHEMA_INVALID", "$",
                    "外部数据源返回空响应");
            }
            adapter.validateAndMap(definition, raw.value());
            return raw;
        };
    }

    private VariableSnapshot handleGatewayResult(VariableDefinition definition, ExternalDataQueryAdapter adapter,
                                                 VariableResolutionContext context, DataSourceCallRequest request,
                                                 DataSourceCallResult result) {
        if (!result.successful()) {
            String degradeCode = result.callLog().getDegradeCode();
            if (degradeCode != null && degradeCode.startsWith("EXTERNAL_RESPONSE_")) {
                publishAlert(new ExternalDataAlert(adapter.dataSourceCode(), adapter.providerCode(),
                    definition.variableCode(), degradeCode, result.callLog().getDegradeReason(),
                    request.decisionId(), context.decisionTime()));
            }
            return VariableSnapshot.missing(mapStatus(result.status()));
        }
        return mapRawResponse(definition, adapter, context, result.response());
    }

    private VariableSnapshot mapRawResponse(VariableDefinition definition, ExternalDataQueryAdapter adapter,
                                            VariableResolutionContext context, DataSourceResponse response) {
        Object mapped;
        try {
            mapped = adapter.validateAndMap(definition, response.value());
        } catch (DataSourceResponseAnomalyException exception) {
            publishAlert(new ExternalDataAlert(adapter.dataSourceCode(), adapter.providerCode(),
                definition.variableCode(), exception.getCode(), exception.getMessage(), decisionId(context),
                context.decisionTime()));
            return VariableSnapshot.missing(MissingReason.FETCH_ERROR);
        }
        if (response.availableTime().isAfter(context.decisionTime())) {
            return new VariableSnapshot(null, response.eventTime(), response.availableTime(),
                MissingReason.FETCH_ERROR);
        }
        return VariableSnapshot.present(mapped, response.eventTime(), response.availableTime());
    }

    private ExternalCacheService.CachedResponse safeLookupCache(String cacheKey, String apiKey, Instant now) {
        try {
            return cacheService.lookup(cacheKey, apiKey, now);
        } catch (RuntimeException exception) {
            log.warn("外部数据缓存读取失败，按未命中处理 cacheKeyHash={}",
                Integer.toHexString(StringUtils.blankToDefault(cacheKey, "").hashCode()));
            return null;
        }
    }

    private void safeRecordReuse(String cacheKey) {
        try {
            cacheService.recordReuse(cacheKey);
        } catch (RuntimeException exception) {
            log.warn("外部数据缓存复用计数更新失败 cacheKeyHash={}", Integer.toHexString(cacheKey.hashCode()));
        }
    }

    private FetchOutcome await(CompletableFuture<FetchOutcome> future) {
        try {
            return future.join();
        } catch (CompletionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("外部数据同决策去重等待失败", cause);
        }
    }

    private boolean authorizationUsable(DataSourceAuthorization authorization, String purpose,
                                        Set<String> requiredScopes, Instant now) {
        if (authorization == null) {
            return false;
        }
        if (authorization.expiresAt() != null && !now.isBefore(authorization.expiresAt())) {
            return false;
        }
        if (authorization.validFrom() != null && now.isBefore(authorization.validFrom())) {
            return false;
        }
        return purpose.equals(authorization.purpose()) && authorization.scopes().containsAll(requiredScopes);
    }

    private boolean cacheEnabled(RiskExternalDataProperties.Provider config) {
        return properties.isSubjectCacheEnabled() && config.getCacheTtl() != null
            && !config.getCacheTtl().isZero() && !config.getCacheTtl().isNegative()
            && StringUtils.isNotBlank(config.getApiKey());
    }

    private String cacheKey(String datasourceCode, String subjectType, String subjectHash, String dataVersion) {
        return datasourceCode + ":" + subjectType + ":" + subjectHash + ":" + dataVersion;
    }

    private String sceneCode(VariableResolutionContext context) {
        Object value = contextValue(context, "sceneCode");
        return value == null ? "" : String.valueOf(value);
    }

    private Long productId(VariableResolutionContext context) {
        Object value = contextValue(context, "productId");
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.valueOf(String.valueOf(value).trim());
            } catch (NumberFormatException exception) {
                return null;
            }
        }
        return null;
    }

    private Object contextValue(VariableResolutionContext context, String key) {
        com.folypay.risk.core.variable.VariableSnapshot snapshot = context.contextValues().get(key);
        return snapshot == null ? null : snapshot.value();
    }

    private DataSourceCallRequest buildRequest(VariableDefinition definition, VariableResolutionContext context,
                                               ExternalDataQueryAdapter adapter,
                                               RiskExternalDataProperties.Provider config,
                                               Set<String> requiredScopes,
                                               DataSourceAuthorization authorization) {
        String dataVersion = StringUtils.blankToDefault(context.dataVersion(), "");
        String field = StringUtils.blankToDefault(definition.sourceField(), definition.variableCode());
        String requestHash = EncryptUtils.encryptBySha256(adapter.dataSourceCode() + "|" + context.subjectKey()
            + "|" + definition.variableCode() + "|" + definition.calculationVersion() + "|"
            + context.decisionTime() + "|" + dataVersion);
        String requestId = "EXT-" + adapter.dataSourceCode() + "-" + requestHash.substring(0, 16);
        Map<String, Object> summaryFields = new LinkedHashMap<>();
        summaryFields.put("dataSource", adapter.dataSourceCode());
        summaryFields.put("variable", definition.variableCode());
        summaryFields.put("field", field);
        summaryFields.put("subject", "***");
        String summary = jsonMapper.writeValueAsString(summaryFields);
        Map<String, Object> queryParameters = new LinkedHashMap<>();
        queryParameters.put("subjectKey", context.subjectKey());
        queryParameters.put("variableCode", definition.variableCode());
        queryParameters.put("sourceField", field);
        queryParameters.put("dataVersion", dataVersion);
        BigDecimal fee = config.getFeeAmount() == null ? BigDecimal.ZERO : config.getFeeAmount();
        return new DataSourceCallRequest(requestId, decisionId(context), null, adapter.dataSourceCode(),
            adapter.providerCode(), 0, config.getPurpose(), requiredScopes, requestHash, summary,
            config.getRequestTimeout(), fee, "MXN", authorization, queryParameters);
    }

    private ProviderConfig resolveProvider(ExternalDataQueryAdapter adapter, String sourceCode) {
        Set<String> aliases = new LinkedHashSet<>(adapter.aliases());
        aliases.add(sourceCode);
        aliases.add(adapter.dataSourceCode());
        RiskExternalDataProperties.Provider direct = properties.getProviders().get(sourceCode);
        if (direct != null) {
            return new ProviderConfig(direct, aliases);
        }
        for (Map.Entry<String, RiskExternalDataProperties.Provider> entry : properties.getProviders().entrySet()) {
            if (aliases.stream().anyMatch(alias -> alias.equalsIgnoreCase(entry.getKey()))) {
                return new ProviderConfig(entry.getValue(), aliases);
            }
        }
        return null;
    }

    private Map<String, Object> rawContextValues(VariableResolutionContext context) {
        Map<String, Object> result = new LinkedHashMap<>();
        context.contextValues().forEach((key, snapshot) -> {
            if (snapshot != null) {
                result.put(key, snapshot.value());
            }
        });
        return result;
    }

    private Long decisionId(VariableResolutionContext context) {
        com.folypay.risk.core.variable.VariableSnapshot snapshot = context.contextValues().get("decisionId");
        if (snapshot == null || snapshot.value() == null) {
            return null;
        }
        if (snapshot.value() instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(snapshot.value()));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private MissingReason mapStatus(DataSourceResponseStatus status) {
        return switch (status) {
            case BLOCKED -> MissingReason.NO_AUTH;
            case TIMEOUT -> MissingReason.TIMEOUT;
            case CIRCUIT_OPEN -> MissingReason.SOURCE_UNAVAILABLE;
            case FAIL -> MissingReason.FETCH_ERROR;
            case SUCCESS -> throw new IllegalStateException("成功状态不应进入失败映射");
        };
    }

    private void publishAlert(ExternalDataAlert alert) {
        try {
            alertPublisher.publish(alert);
        } catch (RuntimeException exception) {
            log.warn("外部数据适配异常告警发送失败 dataSource={} code={}", alert.dataSourceCode(), alert.anomalyCode());
        }
    }

    private record ProviderConfig(RiskExternalDataProperties.Provider config, Set<String> aliases) {
    }

    private record FetchOutcome(DataSourceCallResult result, boolean denied) {
        static FetchOutcome deniedOutcome() {
            return new FetchOutcome(null, true);
        }

        static FetchOutcome successOutcome(DataSourceCallResult result) {
            return new FetchOutcome(result, false);
        }
    }
}
