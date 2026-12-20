package com.folypay.credit.core.identity;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Kynect / ChromaLive 协议客户端；不在日志或异常中输出地址令牌、密钥、影像或响应正文。 */
public class KynectIdentityClient {

    private static final Duration MIN_TOKEN_TTL = Duration.ofMinutes(1);
    private final CreditIdentityProperties.Kynect properties;
    private final JsonMapper jsonMapper = new JsonMapper();
    private final HttpClient httpClient;
    private final Map<String, TokenEntry> tokens = new ConcurrentHashMap<>();
    private final Clock clock;

    public KynectIdentityClient(CreditIdentityProperties.Kynect properties) {
        this(properties, Clock.systemUTC());
    }

    KynectIdentityClient(CreditIdentityProperties.Kynect properties, Clock clock) {
        this.properties = properties;
        validate(properties);
        this.clock = clock;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(properties.getConnectTimeout())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    }

    /** Hybrid OAuth token for the hosted H5 page; cached separately for Kynect and ChromaLive. */
    public String hostedLivenessUrl(String bizNum) {
        String accountId = chromaAccountId();
        String token = accessToken("chroma", accountId, chromaAppKey());
        String returnUrl = URLEncoder.encode(properties.getReturnUrl(), StandardCharsets.UTF_8);
        return stripSlash(properties.getBaseUrl()) + "/static/index.html#/colorful?account_id="
            + URLEncoder.encode(accountId, StandardCharsets.UTF_8) + "&token="
            + URLEncoder.encode(token, StandardCharsets.UTF_8) + "&lang="
            + URLEncoder.encode(properties.getLang(), StandardCharsets.UTF_8) + "&orientation_mode="
            + properties.getOrientationMode() + "&return_url=" + returnUrl;
    }

    public KynectResponse ocr(byte[] frontImage, String filename, String contentType) {
        List<MultipartPart> parts = new ArrayList<>();
        parts.add(MultipartPart.file("front_file", filename, contentType, frontImage));
        parts.add(MultipartPart.field("product", "IDRecognition"));
        return response(postMultipart("/api/ocr", parts, defaultAccount(), defaultKey()));
    }

    public KynectResponse ocrBase64(String frontBase64, String backBase64) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("front", frontBase64);
        if (StringUtils.isNotBlank(backBase64)) {
            body.put("back", backBase64);
        }
        body.put("product", "IDRecognition");
        return signedJson("/api/ocr-base64", body, body, defaultAccount(), defaultKey());
    }

    public KynectResponse faceCompare(byte[] face1, byte[] face2) {
        List<MultipartPart> parts = new ArrayList<>();
        parts.add(MultipartPart.file("face1_file", "liveness.jpg", imageType(face1), face1));
        parts.add(MultipartPart.file("face2_file", "identity.jpg", imageType(face2), face2));
        return response(postMultipart("/api/face-compare", parts, defaultAccount(), defaultKey()));
    }

    public KynectResponse faceCompareBase64(String face1, String face2) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("face1", face1);
        body.put("face2", face2);
        return signedJson("/api/face-compare-base64", body, body, defaultAccount(), defaultKey());
    }

    /** H5 ChromaLive查单；4001/4005或签名报错时仅切换签名口径重试一次，不重建业务会话。 */
    public KynectResponse chromaLivenessResult(String bizNum, String requestId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("biz_num", bizNum);
        body.put("request_id", requestId);
        body.put("return_best_image", "Y");
        Map<String, Object> twoFields = new LinkedHashMap<>();
        twoFields.put("biz_num", bizNum);
        twoFields.put("request_id", requestId);
        String accountId = chromaAccountId();
        String appKey = chromaAppKey();
        boolean includeAll = properties.isSignIncludeAllParams();
        KynectResponse result = signedJson("/api/chroma-liveness/h5-lite-result", body,
            includeAll ? body : twoFields, accountId, appKey);
        if (result.signatureError()) {
            result = signedJson("/api/chroma-liveness/h5-lite-result", body,
                includeAll ? twoFields : body, accountId, appKey);
        }
        return result;
    }

    KynectResponse signedJson(String path, Map<String, Object> body, Map<String, Object> signFields,
                              String accountId, String appKey) {
        String json = jsonMapper.writeValueAsString(body);
        String signPayload = jsonMapper.writeValueAsString(signFields);
        Map<String, String> headers = signatureHeaders(accountId, appKey, signPayload);
        return response(postJson(path, json, headers));
    }

    private KynectResponse response(HttpResult result) {
        if (result.status() < 200 || result.status() >= 300) {
            throw new KynectProtocolException("KYNECT_HTTP_" + result.status());
        }
        try {
            JsonNode root = jsonMapper.readTree(result.body());
            if (root == null || !root.isObject()) {
                throw new KynectProtocolException("KYNECT_RESPONSE_INVALID");
            }
            return new KynectResponse(text(root, "code"), text(root, "msg"), text(root, "req_id"),
                root.get("data"), result.body());
        } catch (KynectProtocolException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new KynectProtocolException("KYNECT_RESPONSE_INVALID");
        }
    }

    private String accessToken(String cacheKey, String accountId, String appKey) {
        Instant now = clock.instant();
        TokenEntry existing = tokens.get(cacheKey);
        if (existing != null && now.isBefore(existing.usableUntil())) {
            return existing.token();
        }
        synchronized (tokens) {
            existing = tokens.get(cacheKey);
            if (existing != null && clock.instant().isBefore(existing.usableUntil())) {
                return existing.token();
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("account_id", accountId);
            body.put("app_key", appKey);
            KynectResponse response = response(postJson("/api/oauth", jsonMapper.writeValueAsString(body),
                Map.of("Content-Type", "application/json; charset=UTF-8")));
            JsonNode data = response.data();
            String token = data == null ? null : text(data, "token");
            if (!response.success() || StringUtils.isBlank(token)) {
                throw new KynectProtocolException("KYNECT_OAUTH_FAILED");
            }
            Duration ttl = properties.getTokenTtl();
            if (ttl == null || ttl.minusSeconds(Math.max(0L, properties.getTokenRefreshSkewSeconds())).isNegative()) {
                throw new KynectProtocolException("KYNECT_TOKEN_TTL_INVALID");
            }
            Instant issued = clock.instant();
            tokens.put(cacheKey, new TokenEntry(token, issued.plus(ttl)));
            return token;
        }
    }

    private HttpResult postJson(String path, String json, Map<String, String> headers) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .timeout(properties.getRequestTimeout())
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
            headers.forEach(builder::header);
            return send(builder.build());
        } catch (IllegalArgumentException exception) {
            throw new KynectProtocolException("KYNECT_URL_INVALID");
        }
    }

    private HttpResult postMultipart(String path, List<MultipartPart> parts, String accountId, String appKey) {
        String boundary = "----FolypayKynect" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            for (MultipartPart part : parts) {
                output.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                if (part.filename() == null) {
                    output.write(("Content-Disposition: form-data; name=\"" + part.name() + "\"\r\n\r\n")
                        .getBytes(StandardCharsets.UTF_8));
                    output.write(part.content());
                    output.write("\r\n".getBytes(StandardCharsets.UTF_8));
                } else {
                    output.write(("Content-Disposition: form-data; name=\"" + part.name() + "\"; filename=\""
                        + part.filename() + "\"\r\nContent-Type: " + part.contentType() + "\r\n\r\n")
                        .getBytes(StandardCharsets.UTF_8));
                    output.write(part.content());
                    output.write("\r\n".getBytes(StandardCharsets.UTF_8));
                }
            }
            output.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new KynectProtocolException("KYNECT_MULTIPART_FAILED");
        }
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .timeout(properties.getRequestTimeout())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(output.toByteArray()));
            signatureHeaders(accountId, appKey, null).forEach(builder::header);
            return send(builder.build());
        } catch (IllegalArgumentException exception) {
            throw new KynectProtocolException("KYNECT_URL_INVALID");
        }
    }

    private HttpResult send(HttpRequest request) {
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new HttpResult(response.statusCode(), response.body());
        } catch (java.net.http.HttpTimeoutException exception) {
            throw new KynectProtocolException("KYNECT_TIMEOUT");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new KynectProtocolException("KYNECT_INTERRUPTED");
        } catch (IOException exception) {
            throw new KynectProtocolException("KYNECT_TRANSPORT_FAILURE");
        }
    }

    private Map<String, String> signatureHeaders(String accountId, String appKey, String signPayload) {
        String uuid = UUID.randomUUID().toString().toLowerCase(java.util.Locale.ROOT);
        long timestamp = System.currentTimeMillis();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("account_id", accountId);
        headers.put("uuid", uuid);
        headers.put("timestamp", String.valueOf(timestamp));
        headers.put("authorize", authorize(accountId, appKey, timestamp, uuid));
        if (signPayload != null && !signPayload.isEmpty()) {
            headers.put("sign", sign(appKey, signPayload));
        }
        return headers;
    }

    static String authorize(String accountId, String appKey, long timestamp, String uuid) {
        return DigestUtil.sha256Hex("a=" + accountId + "&k=" + appKey + "&t=" + timestamp + "&u=" + uuid);
    }

    static String sign(String appKey, String json) {
        return DigestUtil.sha256Hex("params=" + canonicalJson(json) + "&key=" + appKey);
    }

    static String canonicalJson(String json) {
        try {
            return new JsonMapper().writeValueAsString(sort(new JsonMapper().readTree(json)));
        } catch (RuntimeException exception) {
            throw new KynectProtocolException("KYNECT_SIGN_PAYLOAD_INVALID");
        }
    }

    private static Object sort(JsonNode node) {
        if (node.isObject()) {
            Map<String, Object> sorted = new TreeMap<>();
            node.properties().forEach(entry -> sorted.put(entry.getKey(), sort(entry.getValue())));
            return sorted;
        }
        if (node.isArray()) {
            List<Object> list = new ArrayList<>();
            node.forEach(item -> list.add(sort(item)));
            return list;
        }
        if (node.isTextual()) {
            return node.asText();
        }
        if (node.isNumber()) {
            return node.numberValue();
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        if (node.isNull()) {
            return null;
        }
        return node.asText();
    }

    private URI uri(String path) {
        return URI.create(stripSlash(properties.getBaseUrl()) + path);
    }

    private static String stripSlash(String value) {
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static String imageType(byte[] content) {
        if (content != null && content.length >= 8 && (content[0] & 0xff) == 0x89
            && content[1] == 0x50 && content[2] == 0x4e && content[3] == 0x47) {
            return "image/png";
        }
        return "image/jpeg";
    }

    private static void validate(CreditIdentityProperties.Kynect value) {
        boolean missing = value == null || StringUtils.isBlank(value.getBaseUrl())
            || !(value.getBaseUrl().startsWith("https://") || value.getBaseUrl().startsWith("http://"))
            || StringUtils.isBlank(value.getAccountId()) || StringUtils.isBlank(value.getAppKey())
            || StringUtils.isBlank(value.getChromaAccountId()) || StringUtils.isBlank(value.getChromaAppKey())
            || StringUtils.isBlank(value.getReturnUrl())
            || !(value.getReturnUrl().startsWith("https://") || value.getReturnUrl().startsWith("http://"))
            || value.getConnectTimeout() == null || value.getConnectTimeout().isNegative()
            || value.getConnectTimeout().isZero() || value.getRequestTimeout() == null
            || value.getRequestTimeout().isNegative() || value.getRequestTimeout().isZero()
            || value.getTokenTtl() == null || value.getTokenTtl().compareTo(MIN_TOKEN_TTL) < 0;
        if (missing) {
            throw new IllegalStateException(
                "Kynect身份配置不完整：需要credit.identity.kynect.base-url/account-id/app-key/chroma-account-id/chroma-app-key/return-url及有效超时");
        }
    }

    private String defaultAccount() {
        return properties.getAccountId();
    }

    private String defaultKey() {
        return properties.getAppKey();
    }

    private String chromaAccountId() {
        return StringUtils.isBlank(properties.getChromaAccountId())
            ? properties.getAccountId() : properties.getChromaAccountId();
    }

    private String chromaAppKey() {
        return StringUtils.isBlank(properties.getChromaAppKey())
            ? properties.getAppKey() : properties.getChromaAppKey();
    }

    private record HttpResult(int status, String body) {
    }

    private record TokenEntry(String token, Instant usableUntil) {
    }

    private record MultipartPart(String name, String filename, String contentType, byte[] content) {
        static MultipartPart field(String name, String value) {
            return new MultipartPart(name, null, null, value.getBytes(StandardCharsets.UTF_8));
        }

        static MultipartPart file(String name, String filename, String contentType, byte[] content) {
            return new MultipartPart(name, filename, contentType, Base64.getDecoder().decode(
                Base64.getEncoder().encodeToString(content)));
        }
    }
}
