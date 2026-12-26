package com.folypay.risk.core.datasource;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.config.properties.RiskExternalDataProperties;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * 通用 HTTP JSON 外部数据客户端：凭证仅来自配置（环境变量注入），日志与异常不输出响应明文。
 */
public final class HttpJsonDataSourceClient implements DataSourceClient {

    private final RiskExternalDataProperties.Provider config;
    private final JsonMapper jsonMapper;
    private final String relativePath;
    private final HttpClient httpClient;

    public HttpJsonDataSourceClient(RiskExternalDataProperties.Provider config, JsonMapper jsonMapper,
                                    String relativePath) {
        this.config = Objects.requireNonNull(config, "数据源配置不能为空");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "JSON解析器不能为空");
        this.relativePath = StringUtils.blankToDefault(relativePath, "");
        Duration connectTimeout = config.getConnectTimeout() == null || config.getConnectTimeout().isZero()
            ? Duration.ofSeconds(2) : config.getConnectTimeout();
        this.httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
    }

    @Override
    public DataSourceResponse fetch(DataSourceCallRequest request) throws Exception {
        if (StringUtils.isBlank(config.getBaseUrl()) || StringUtils.isBlank(config.getApiKey())) {
            throw new IllegalStateException("外部数据源地址或凭证未配置");
        }
        URI uri = URI.create(stripTrailingSlash(config.getBaseUrl()) + normalizePath(relativePath));
        Duration timeout = request.timeout().isZero() ? Duration.ofSeconds(3) : request.timeout();
        String payload = jsonMapper.writeValueAsString(request.queryParameters());
        HttpRequest httpRequest = HttpRequest.newBuilder(uri)
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Authorization", "Bearer " + config.getApiKey())
            .header("X-Request-Id", request.requestId())
            .POST(HttpRequest.BodyPublishers.ofString(payload))
            .build();
        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("外部数据源HTTP状态异常: " + status);
        }
        Map<?, ?> body;
        try {
            body = jsonMapper.readValue(response.body(), Map.class);
        } catch (RuntimeException exception) {
            throw new DataSourceResponseAnomalyException("EXTERNAL_RESPONSE_INVALID_JSON", "$",
                "外部数据源返回非JSON对象响应");
        }
        if (body == null) {
            throw new DataSourceResponseAnomalyException("EXTERNAL_RESPONSE_SCHEMA_INVALID", "$",
                "外部数据源返回空JSON响应");
        }
        Instant eventTime = headerInstant(response, "X-Event-Time", Instant.now());
        Instant availableTime = headerInstant(response, "X-Available-Time", eventTime);
        String responseHash = EncryptUtils.encryptBySha256(response.body() == null ? "" : response.body());
        return new DataSourceResponse(body, eventTime, availableTime, responseHash, uri.toString(), status);
    }

    private Instant headerInstant(HttpResponse<?> response, String name, Instant fallback) {
        String raw = response.headers().firstValue(name).orElse("");
        if (StringUtils.isBlank(raw)) {
            return fallback;
        }
        try {
            return Instant.parse(raw.trim());
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private static String normalizePath(String value) {
        if (StringUtils.isBlank(value)) {
            return "";
        }
        return value.startsWith("/") ? value : "/" + value;
    }
}
