package com.folypay.credit.core.payment;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Cashier HTTP 适配客户端，只处理协议，不修改支付交易或账务。 */
public class CashierPaymentClient {

    private final CreditPaymentProperties properties;
    private final JsonMapper jsonMapper;
    private final HttpClient httpClient;
    private final Clock clock;
    private final Supplier<String> nonceSupplier;

    public CashierPaymentClient(CreditPaymentProperties properties, JsonMapper jsonMapper) {
        this(properties, jsonMapper, Clock.systemUTC(), () -> UUID.randomUUID().toString().replace("-", ""));
    }

    public CashierPaymentClient(CreditPaymentProperties properties, JsonMapper jsonMapper,
                                Clock clock, Supplier<String> nonceSupplier) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.nonceSupplier = nonceSupplier;
        Duration connect = properties.getCashier().getConnectTimeout() == null
            ? Duration.ofSeconds(5) : properties.getCashier().getConnectTimeout();
        this.httpClient = HttpClient.newBuilder().connectTimeout(connect)
            .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    public PaymentChannelResponse create(PaymentChannelRequest request) {
        return execute("POST", properties.getCashier().getCreatePath(), request, createBody(request));
    }

    public PaymentChannelResponse query(PaymentChannelRequest request) {
        String path = properties.getCashier().getQueryPath();
        if (path.contains("{paymentNo}")) {
            path = path.replace("{paymentNo}", encode(request.getPaymentNo()));
        } else {
            path = path + (path.contains("?") ? "&" : "?") + "paymentNo=" + encode(request.getPaymentNo());
        }
        return execute("GET", path, request, null);
    }

    public PaymentChannelResponse instruction(PaymentChannelRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("paymentNo", request.getPaymentNo());
        body.put("channel", request.getChannel());
        body.put("amount", plain(request.getAmount()));
        body.put("currency", request.getCurrency());
        return execute("POST", properties.getCashier().getInstructionPath(), request, body);
    }

    public PaymentSettlementResponse settlement(PaymentSettlementRequest request) {
        CreditPaymentProperties.Cashier cashier = properties.getCashier();
        if (!cashier.isEnabled() || StringUtils.isBlank(cashier.getBaseUrl())
            || StringUtils.isBlank(cashier.getSettlementPath())) {
            throw new ServiceException("Cashier对账配置不完整");
        }
        String path = cashier.getSettlementPath();
        String query = "merchantId=" + encode(request.getMerchantId())
            + "&channel=" + encode(request.getChannel())
            + "&paymentType=" + encode(request.getPaymentType())
            + "&businessDate=" + encode(String.valueOf(request.getBusinessDate()))
            + "&timezone=" + encode(request.getTimezone());
        path = path + (path.contains("?") ? "&" : "?") + query;
        String raw = "";
        String timestamp = String.valueOf(clock.millis());
        String nonce = nonceSupplier.get();
        String signature = CashierSignature.sign(cashier.getPlatformCode(), cashier.getApiKey(),
            timestamp, nonce, raw.getBytes(StandardCharsets.UTF_8), cashier.getApiSecret());
        try {
            URI uri = URI.create(stripTrailingSlash(cashier.getBaseUrl())
                + (path.startsWith("/") ? path : "/" + path));
            HttpRequest httpRequest = HttpRequest.newBuilder(uri)
                .timeout(cashier.getRequestTimeout())
                .header("Accept", "application/json")
                .header("X-Platform-Code", cashier.getPlatformCode())
                .header("X-Api-Key", cashier.getApiKey())
                .header("X-Timestamp", timestamp)
                .header("X-Nonce", nonce)
                .header("X-Signature", signature)
                .GET().build();
            HttpResponse<String> response = httpClient.send(httpRequest,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ServiceException("渠道对账快照不可用:HTTP_" + response.statusCode());
            }
            JsonNode root = jsonMapper.readTree(response.body());
            JsonNode data = root == null ? null : root.get("data");
            if (data == null || !data.isObject()) {
                data = root;
            }
            if (data == null || !data.isObject()) {
                throw new ServiceException("渠道对账快照响应格式非法");
            }
            PaymentSettlementResponse snapshot = new PaymentSettlementResponse();
            snapshot.setSnapshotVersion(truncate(firstText(data, "snapshotVersion", "version", "statementId"), 128));
            snapshot.setFileRef(truncate(firstText(data, "fileRef", "fileUrl", "statementRef"), 500));
            JsonNode records = data.get("records");
            if (records == null || !records.isArray()) {
                throw new ServiceException("渠道对账快照缺少records");
            }
            for (JsonNode item : records) {
                PaymentSettlementRecord record = new PaymentSettlementRecord();
                record.setChannelTradeNo(truncate(firstText(item, "channelTradeNo", "transactionId", "tradeNo"), 128));
                record.setMerchantOrderNo(truncate(firstText(item, "merchantOrderNo", "paymentNo", "orderNo"), 128));
                record.setBusinessRequestNo(truncate(firstText(item, "businessRequestNo", "requestNo"), 128));
                record.setMerchantId(truncate(firstText(item, "merchantId"), 64));
                record.setChannel(truncate(firstText(item, "channel"), 32));
                String originalStatus = firstText(item, "originalStatus", "channelStatus", "status");
                record.setOriginalStatus(truncate(originalStatus, 64));
                record.setStatus(truncate(firstText(item, "status", "result"), 64));
                record.setAmount(decimal(item, "amount", "orderAmount"));
                record.setReceivedAmount(decimal(item, "receivedAmount", "paidAmount", "settledAmount"));
                record.setCurrency(truncate(firstText(item, "currency"), 8));
                record.setOccurredAt(time(firstText(item, "occurredAt", "createdAt", "eventTime")));
                record.setFinalTime(time(firstText(item, "finalTime", "paidAt", "completedAt")));
                snapshot.getRecords().add(record);
            }
            return snapshot;
        } catch (ServiceException exception) {
            throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ServiceException("渠道对账快照请求中断");
        } catch (IOException | RuntimeException exception) {
            throw new ServiceException("渠道对账快照暂不可用");
        }
    }

    private Map<String, Object> createBody(PaymentChannelRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("merchantId", request.getMerchantId());
        body.put("paymentNo", request.getPaymentNo());
        body.put("paymentType", request.getPaymentType());
        body.put("businessRequestNo", request.getBusinessRequestNo());
        body.put("businessNo", request.getBusinessNo());
        body.put("channel", request.getChannel());
        body.put("amount", plain(request.getAmount()));
        body.put("currency", request.getCurrency());
        body.put("callbackUrl", properties.getCashier().getCallbackUrl());
        if (StringUtils.isNotBlank(request.getCustomerId())) {
            body.put("customerId", request.getCustomerId());
        }
        if (request.getPeriodNo() != null) {
            body.put("periodNo", request.getPeriodNo());
        }
        if ("DISBURSEMENT".equals(request.getPaymentType()) && StringUtils.isNotBlank(request.getSettlementClabe())) {
            body.put("beneficiaryAccount", request.getSettlementClabe());
        }
        return body;
    }

    private PaymentChannelResponse execute(String method, String path, PaymentChannelRequest request,
                                           Map<String, Object> body) {
        CreditPaymentProperties.Cashier cashier = properties.getCashier();
        if (!cashier.isEnabled() || StringUtils.isBlank(cashier.getBaseUrl())
            || StringUtils.isBlank(cashier.getApiKey()) || StringUtils.isBlank(cashier.getApiSecret())) {
            throw new ServiceException("Cashier支付配置不完整");
        }
        String raw = body == null ? "" : jsonMapper.writeValueAsString(body);
        String timestamp = String.valueOf(clock.millis());
        String nonce = nonceSupplier.get();
        String signature = CashierSignature.sign(cashier.getPlatformCode(), cashier.getApiKey(),
            timestamp, nonce, raw.getBytes(StandardCharsets.UTF_8), cashier.getApiSecret());
        try {
            URI uri = URI.create(stripTrailingSlash(cashier.getBaseUrl()) + (path.startsWith("/") ? path : "/" + path));
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(cashier.getRequestTimeout())
                .header("Accept", "application/json")
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("X-Platform-Code", cashier.getPlatformCode())
                .header("X-Api-Key", cashier.getApiKey())
                .header("X-Timestamp", timestamp)
                .header("X-Nonce", nonce)
                .header("X-Signature", signature)
                .header("X-Request-Id", request.getRequestNo());
            if ("GET".equals(method)) {
                builder.GET();
            } else {
                builder.method(method, HttpRequest.BodyPublishers.ofString(raw, StandardCharsets.UTF_8));
            }
            HttpResponse<String> http = httpClient.send(builder.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return map(http.statusCode(), http.body());
        } catch (java.net.http.HttpTimeoutException exception) {
            return unknown("CASHIER_TIMEOUT");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return unknown("CASHIER_INTERRUPTED");
        } catch (IOException | IllegalArgumentException exception) {
            return unknown("CASHIER_TRANSPORT_FAILURE");
        }
    }

    private PaymentChannelResponse map(int httpStatus, String raw) {
        if (httpStatus == 429 || httpStatus >= 500) {
            return unknown("CASHIER_HTTP_" + httpStatus);
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(raw == null ? "" : raw);
        } catch (RuntimeException exception) {
            return unknown("CASHIER_RESPONSE_INVALID");
        }
        if (root == null || !root.isObject()) {
            return unknown("CASHIER_RESPONSE_INVALID");
        }
        JsonNode data = root.get("data");
        if (data == null || !data.isObject()) {
            data = root;
        }
        PaymentChannelResponse response = new PaymentChannelResponse();
        response.setHttpStatus(httpStatus);
        String rawStatus = firstText(data, "status", "state", "paymentStatus");
        if (StringUtils.isBlank(rawStatus)) {
            rawStatus = httpStatus >= 400 ? "UNKNOWN" : firstText(root, "status", "result");
        }
        response.setChannelStatus(truncate(rawStatus, 64));
        response.setStatus(rawStatus);
        response.setChannelTradeNo(truncate(firstText(data, "channelTradeNo", "transactionId", "tradeNo"), 128));
        response.setPayUrl(safeUrl(firstText(data, "payUrl", "paymentUrl", "checkoutUrl")));
        response.setPaymentInstruction(truncate(firstText(data, "paymentInstruction", "instructions", "clabeMessage"), 2000));
        response.setReferenceNo(truncate(firstText(data, "referenceNo", "reference", "paymentReference"), 128));
        response.setValidUntil(time(firstText(data, "validUntil", "expiresAt", "expireTime")));
        response.setAmount(decimal(data, "amount", "orderAmount", "principalAmount"));
        response.setReceivedAmount(decimal(data, "receivedAmount", "paidAmount", "settledAmount", "totalPaid"));
        response.setFeeAmount(decimal(data, "feeAmount", "fee"));
        response.setTaxAmount(decimal(data, "taxAmount", "tax", "ivaAmount"));
        response.setCurrency(truncate(firstText(data, "currency"), 8));
        response.setFailureCode(truncate(firstText(data, "failureCode", "errorCode", "code"), 64));
        response.setFailureMessage(truncate(firstText(data, "failureMessage", "errorMessage", "message"), 500));
        response.setFinalTime(time(firstText(data, "finalTime", "paidAt", "completedAt")));
        return response;
    }

    private PaymentChannelResponse unknown(String code) {
        PaymentChannelResponse response = new PaymentChannelResponse();
        response.setStatus("UNKNOWN");
        response.setChannelStatus(code);
        response.setFailureCode(code);
        response.setFailureMessage("provider result unknown; query original transaction");
        return response;
    }

    private static String firstText(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode value = node.get(field);
            if (value != null && !value.isNull() && !value.isMissingNode()) {
                if (value.isTextual() || value.isNumber() || value.isBoolean()) {
                    String text = value.asText();
                    if (StringUtils.isNotBlank(text)) {
                        return text;
                    }
                }
            }
        }
        return null;
    }

    private static BigDecimal decimal(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode value = node.get(field);
            if (value == null || value.isNull()) {
                continue;
            }
            try {
                if (value.isNumber()) {
                    return value.decimalValue();
                }
                if (value.isTextual() && value.asText().matches("-?\\d{1,18}(\\.\\d{1,8})?")) {
                    return new BigDecimal(value.asText());
                }
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        return null;
    }

    private static LocalDateTime time(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (RuntimeException ignored) {
            try {
                return LocalDateTime.parse(value);
            } catch (RuntimeException ignoredAgain) {
                return null;
            }
        }
    }

    private static String safeUrl(String value) {
        if (StringUtils.isBlank(value) || value.length() > 1000) {
            return null;
        }
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            return StringUtils.isNotBlank(uri.getHost())
                && ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) ? value : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String truncate(String value, int max) {
        return value == null ? null : value.substring(0, Math.min(value.length(), max));
    }

    private static String stripTrailingSlash(String value) {
        return value != null && value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
