package com.folypay.risk.core.datasource;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

/**
 * 一次受治理的数据源调用请求；请求摘要必须由调用方脱敏。
 */
public record DataSourceCallRequest(
    String requestId,
    Long decisionId,
    Long featureId,
    String dataSourceCode,
    String providerCode,
    int attemptNo,
    String purpose,
    Set<String> requiredScopes,
    String requestHash,
    String requestSummary,
    Duration timeout,
    BigDecimal feeAmount,
    String currency,
    DataSourceAuthorization authorization,
    Map<String, Object> queryParameters
) {
    public DataSourceCallRequest(String requestId, Long decisionId, Long featureId, String dataSourceCode,
                                 String providerCode, int attemptNo, String purpose, Set<String> requiredScopes,
                                 String requestHash, String requestSummary, Duration timeout, BigDecimal feeAmount,
                                 String currency, DataSourceAuthorization authorization) {
        this(requestId, decisionId, featureId, dataSourceCode, providerCode, attemptNo, purpose, requiredScopes,
            requestHash, requestSummary, timeout, feeAmount, currency, authorization, Map.of());
    }

    public DataSourceCallRequest {
        if (blank(requestId) || blank(dataSourceCode) || blank(providerCode) || blank(purpose)
            || blank(requestHash) || blank(requestSummary) || timeout == null || timeout.isZero()
            || timeout.isNegative() || attemptNo < 0) {
            throw new IllegalArgumentException("数据源请求标识、授权目的、脱敏摘要和正数超时时间不能为空");
        }
        requiredScopes = requiredScopes == null ? Set.of() : Set.copyOf(requiredScopes);
        queryParameters = queryParameters == null ? Map.of() : Map.copyOf(queryParameters);
        feeAmount = feeAmount == null ? BigDecimal.ZERO : feeAmount;
        if (feeAmount.signum() < 0) {
            throw new IllegalArgumentException("数据源调用费用不能为负数");
        }
        currency = blank(currency) ? "MXN" : currency.toUpperCase();
        if (currency.length() != 3) {
            throw new IllegalArgumentException("费用币种必须为三位编码");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
