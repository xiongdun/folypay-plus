package com.folypay.credit.core.payment;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Cashier 通知原始字节验签：先验签和时间窗，再解析字段，禁止重序列化替代原文签名。
 */
@Slf4j
@Component
public class CashierCallbackVerifier {

    private static final int MAX_BODY = 256 * 1024;
    private static final Set<String> CHANNELS = Set.of("SPEI", "OXXO", "CARD", "PAY_PAGE");
    private final CreditPaymentProperties properties;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    @Autowired
    public CashierCallbackVerifier(CreditPaymentProperties properties, JsonMapper jsonMapper) {
        this(properties, jsonMapper, Clock.systemUTC());
    }

    public CashierCallbackVerifier(CreditPaymentProperties properties, JsonMapper jsonMapper, Clock clock) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    public PaymentCallbackEnvelope verify(byte[] rawBody, Map<String, String> headers) {
        if (rawBody == null || rawBody.length == 0 || rawBody.length > MAX_BODY || headers == null) {
            throw reject("CALLBACK_BODY_INVALID", 400);
        }
        Map<String, String> lower = new java.util.HashMap<>();
        headers.forEach((key, value) -> {
            if (key != null) {
                lower.put(key.toLowerCase(Locale.ROOT), value);
            }
        });
        CreditPaymentProperties.Cashier cashier = properties.getCashier();
        if (!cashier.isEnabled() || StringUtils.isBlank(cashier.getCallbackSecret())
            || StringUtils.isBlank(cashier.getPlatformCode()) || StringUtils.isBlank(cashier.getApiKey())) {
            throw reject("CALLBACK_NOT_CONFIGURED", 503);
        }
        String platformCode = required(lower, "x-platform-code");
        String apiKey = required(lower, "x-api-key");
        String timestamp = required(lower, "x-timestamp");
        String nonce = required(lower, "x-nonce");
        String signature = required(lower, "x-signature");
        if (!cashier.getPlatformCode().equals(platformCode) || !cashier.getApiKey().equals(apiKey)) {
            throw reject("CALLBACK_CREDENTIAL_MISMATCH", 401);
        }
        long timestampMillis;
        try {
            timestampMillis = Long.parseLong(timestamp);
        } catch (NumberFormatException exception) {
            throw reject("CALLBACK_TIMESTAMP_INVALID", 401);
        }
        long now = clock.millis();
        long window = Math.max(1L, properties.getCallbackTimestampWindow().toMillis());
        if (Math.abs(now - timestampMillis) > window) {
            throw reject("CALLBACK_TIMESTAMP_OUT_OF_WINDOW", 401);
        }
        if (nonce.length() > 128 || !nonce.matches("[A-Za-z0-9_.:\\-]+")) {
            throw reject("CALLBACK_NONCE_INVALID", 401);
        }
        String expected = CashierSignature.sign(platformCode, apiKey, timestamp, nonce, rawBody,
            cashier.getCallbackSecret());
        if (!CashierSignature.matches(expected, signature)) {
            throw reject("CALLBACK_SIGNATURE_INVALID", 401);
        }

        JsonNode root;
        try {
            root = jsonMapper.readTree(rawBody);
        } catch (RuntimeException exception) {
            throw reject("CALLBACK_JSON_INVALID", 400);
        }
        if (root == null || !root.isObject()) {
            throw reject("CALLBACK_JSON_INVALID", 400);
        }
        String bodyEventId = text(root, "eventId");
        String bodyMerchantId = text(root, "merchantId");
        String bodyChannel = text(root, "channel");
        if (StringUtils.isBlank(bodyEventId) || StringUtils.isBlank(bodyMerchantId)
            || StringUtils.isBlank(bodyChannel)) {
            throw reject("CALLBACK_SIGNED_IDENTITY_MISSING", 400);
        }
        if (StringUtils.isNotBlank(header(lower, "x-event-id"))
            && !bodyEventId.equals(header(lower, "x-event-id"))
            || StringUtils.isNotBlank(header(lower, "x-merchant-id"))
            && !bodyMerchantId.equals(header(lower, "x-merchant-id"))
            || StringUtils.isNotBlank(header(lower, "x-channel"))
            && !bodyChannel.equalsIgnoreCase(header(lower, "x-channel"))) {
            throw reject("CALLBACK_IDENTITY_HEADER_MISMATCH", 401);
        }
        String eventId = bodyEventId;
        String merchantId = bodyMerchantId;
        String channel = bodyChannel;
        if (StringUtils.isBlank(eventId) || eventId.length() > 128
            || eventId.contains(":") && eventId.length() > 128
            || StringUtils.isBlank(merchantId) || merchantId.length() > 64
            || StringUtils.isBlank(channel)) {
            throw reject("CALLBACK_IDENTITY_INCOMPLETE", 400);
        }
        channel = channel.toUpperCase(Locale.ROOT);
        if (!CHANNELS.contains(channel) || !merchantAllowed(channel, merchantId)) {
            throw reject("CALLBACK_MERCHANT_NOT_APPROVED", 403);
        }
        PaymentCallbackEnvelope envelope = new PaymentCallbackEnvelope();
        envelope.setEventId(eventId);
        envelope.setNonce(nonce);
        envelope.setChannel(channel);
        envelope.setMerchantId(merchantId);
        String bodyVersion = firstNonBlank(text(root, "version"), text(root, "callbackVersion"));
        if (StringUtils.isBlank(bodyVersion)) {
            throw reject("CALLBACK_VERSION_MISSING", 400);
        }
        if (StringUtils.isNotBlank(header(lower, "x-callback-version"))
            && !bodyVersion.equals(header(lower, "x-callback-version"))) {
            throw reject("CALLBACK_VERSION_HEADER_MISMATCH", 401);
        }
        envelope.setCallbackVersion(bodyVersion);
        envelope.setMerchantOrderNo(firstText(root, "merchantOrderNo", "paymentNo", "orderNo", "businessNo"));
        envelope.setChannelTradeNo(firstText(root, "channelTradeNo", "transactionId", "tradeNo"));
        envelope.setBusinessRequestNo(firstText(root, "businessRequestNo", "requestNo"));
        envelope.setBillNo(firstText(root, "billNo"));
        envelope.setRawStatus(firstText(root, "status", "result", "state"));
        envelope.setRawChannelStatus(envelope.getRawStatus());
        envelope.setEventType(firstText(root, "eventType"));
        if (StringUtils.isBlank(envelope.getEventType())) {
            envelope.setEventType(eventType(envelope.getRawStatus()));
        }
        envelope.setAmount(decimal(root, "amount", "orderAmount"));
        envelope.setReceivedAmount(decimal(root, "receivedAmount", "paidAmount", "settledAmount"));
        envelope.setFeeAmount(decimal(root, "feeAmount", "fee"));
        envelope.setTaxAmount(decimal(root, "taxAmount", "tax", "ivaAmount"));
        envelope.setCurrency(upper(firstText(root, "currency")));
        envelope.setPayUrl(safeUrl(firstText(root, "payUrl", "paymentUrl", "checkoutUrl")));
        envelope.setPaymentInstruction(truncate(firstText(root, "paymentInstruction", "instructions"), 2000));
        envelope.setReferenceNo(truncate(firstText(root, "referenceNo", "reference", "paymentReference"), 128));
        envelope.setValidUntil(time(firstText(root, "validUntil", "expiresAt", "expireTime")));
        envelope.setFinalTime(time(firstText(root, "finalTime", "paidAt", "completedAt")));
        envelope.setEventTime(time(firstText(root, "eventTime", "occurredAt")));
        if (envelope.getEventTime() == null) {
            envelope.setEventTime(Instant.ofEpochMilli(timestampMillis).atOffset(ZoneOffset.UTC).toLocalDateTime());
        }
        envelope.setFailureCode(truncate(firstText(root, "failureCode", "errorCode"), 64));
        envelope.setFailureMessage(truncate(firstText(root, "failureMessage", "errorMessage", "message"), 500));
        envelope.setPayloadHash(HexFormat.of().formatHex(sha256(rawBody)));
        envelope.setSignatureHash(HexFormat.of().formatHex(sha256(signature.getBytes(StandardCharsets.UTF_8))));
        envelope.setRawBody(rawBody.clone());
        return envelope;
    }

    private boolean merchantAllowed(String channel, String merchantId) {
        if (properties.getLegacyMerchants().contains(merchantId)) {
            return true;
        }
        List<CreditPaymentProperties.Channel> enabled = properties.getChannels().stream()
            .filter(CreditPaymentProperties.Channel::isEnabled).toList();
        return enabled.stream().anyMatch(route -> merchantId.equals(route.getMerchantId())
            && channel.equalsIgnoreCase(route.getCode()));
    }

    private static String required(Map<String, String> headers, String name) {
        String value = header(headers, name);
        if (StringUtils.isBlank(value)) {
            throw reject("CALLBACK_HEADER_MISSING", 400);
        }
        return value;
    }

    private static String header(Map<String, String> headers, String name) {
        String value = headers.get(name);
        return value == null ? null : value.trim();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static String firstText(JsonNode root, String... fields) {
        for (String field : fields) {
            String value = text(root, field);
            if (StringUtils.isNotBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private static String text(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        return node.isValueNode() ? node.asText() : null;
    }

    private static BigDecimal decimal(JsonNode root, String... fields) {
        for (String field : fields) {
            JsonNode node = root.get(field);
            if (node == null || node.isNull()) {
                continue;
            }
            try {
                if (node.isNumber()) {
                    return node.decimalValue();
                }
                if (node.isTextual() && node.asText().matches("-?\\d{1,18}(\\.\\d{1,8})?")) {
                    return new BigDecimal(node.asText());
                }
            } catch (RuntimeException exception) {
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
            return StringUtils.isNotBlank(uri.getHost())
                && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                ? value : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String eventType(String status) {
        String normalized = status == null ? "UNKNOWN" : status.toUpperCase(Locale.ROOT);
        if (Set.of("SUCCESS", "PAID", "SETTLED", "COMPLETED").contains(normalized)) {
            return "PAYMENT_SUCCESS";
        }
        if (Set.of("FAILED", "REJECTED", "CANCELLED", "CANCELED").contains(normalized)) {
            return "PAYMENT_FAILED";
        }
        if (Set.of("EXPIRED", "TIMEOUT").contains(normalized)) {
            return "PAYMENT_EXPIRED";
        }
        return "PAYMENT_PROCESSING";
    }

    private static byte[] sha256(byte[] raw) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(raw);
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    private static String truncate(String value, int max) {
        return value == null ? null : value.substring(0, Math.min(value.length(), max));
    }

    private static String upper(String value) {
        return value == null ? null : value.toUpperCase(Locale.ROOT);
    }

    private static PaymentCallbackRejectedException reject(String reason, int status) {
        return new PaymentCallbackRejectedException(reason, status);
    }
}
