package com.folypay.credit.core.identity;

import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Kynect / ChromaLive 离线协议契约；使用本地HTTP桩，不接触供应商或任何真实凭据。 */
class KynectIdentityClientContractTest {

    private HttpServer server;
    private final Queue<StubResponse> responses = new ConcurrentLinkedQueue<>();
    private final List<CapturedRequest> requests = new CopyOnWriteArrayList<>();
    private MutableClock clock;
    private CreditIdentityProperties.Kynect properties;
    private KynectIdentityClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        clock = new MutableClock(Instant.parse("2026-12-20T00:00:00Z"));
        properties = new CreditIdentityProperties.Kynect();
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        properties.setAccountId("acct-1");
        properties.setAppKey("secret-key-1");
        properties.setChromaAccountId("chroma-acct-1");
        properties.setChromaAppKey("chroma-secret-1");
        properties.setReturnUrl("https://shop.example/credit/identity/kynect/return");
        properties.setLang("es");
        properties.setOrientationMode(0);
        properties.setSignIncludeAllParams(true);
        properties.setTokenTtl(Duration.ofMinutes(55));
        properties.setTokenRefreshSkewSeconds(120L);
        client = new KynectIdentityClient(properties, clock);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void signatureMatchesKynectCanonicalVectors() {
        assertEquals("8a16971d3cac37497edc8781807cc3604bd33ac7ef1334e8b78b516617e36e1c",
            KynectIdentityClient.authorize("acct-1", "secret-key", 1700000000000L, "abc-123"));
        String input = "{\"z\":1,\"a\":{\"y\":true,\"b\":\"x\"},\"arr\":[2,1]}";
        assertEquals("{\"a\":{\"b\":\"x\",\"y\":true},\"arr\":[2,1],\"z\":1}",
            KynectIdentityClient.canonicalJson(input));
        assertEquals("02c41d7ebe6367f6a65a68387394102330810fa6f227d655b8ccb6a1177b38bf",
            KynectIdentityClient.sign("secret-key", input));
    }

    @Test
    void ocrMultipartSendsAuthorizeWithoutBodySignAndParsesFields() {
        responses.add(new StubResponse(200, "{\"code\":\"2000\",\"msg\":\"ok\",\"req_id\":\"REQ-1\","
            + "\"data\":{\"document_type\":\"INE\",\"fields_info\":[{\"field\":\"full_name\",\"value\":\"Ana\"}]}}"));
        KynectResponse response = client.ocr("image-bytes".getBytes(StandardCharsets.UTF_8), "front.jpg", "image/jpeg");
        assertTrue(response.success());
        assertEquals("REQ-1", response.requestId());
        assertEquals("INE", response.data().get("document_type").asText());
        CapturedRequest request = onlyRequest();
        assertEquals("POST", request.method());
        assertEquals("/api/ocr", request.path());
        assertEquals("acct-1", request.header("account_id"));
        assertEquals(KynectIdentityClient.authorize("acct-1", "secret-key-1",
            Long.parseLong(request.header("timestamp")), request.header("uuid")), request.header("authorize"));
        assertNull(request.header("sign"), "multipart仅鉴权，不对报文计算sign");
        assertTrue(request.header("content-type").startsWith("multipart/form-data; boundary="));
        String body = new String(request.body(), StandardCharsets.ISO_8859_1);
        assertTrue(body.contains("name=\"front_file\"; filename=\"front.jpg\""));
        assertTrue(body.contains("name=\"product\"") && body.contains("IDRecognition"));
        assertTrue(body.contains("image-bytes"));
    }

    @Test
    void base64OcrAndFaceCompareSignTheExactJsonBody() {
        responses.add(new StubResponse(200, "{\"code\":\"2000\",\"req_id\":\"R1\",\"data\":{\"fields_info\":[]}}"));
        responses.add(new StubResponse(200, "{\"code\":\"2000\",\"req_id\":\"R2\",\"data\":{\"pass\":true,\"score\":0.93}}"));
        assertTrue(client.ocrBase64("ZnJvbnQ=", null).success());
        KynectResponse face = client.faceCompareBase64("bGl2ZQ==", "ZG9j");
        assertTrue(face.success());
        assertTrue(face.data().get("pass").asBoolean());
        List<CapturedRequest> captured = List.copyOf(requests);
        assertEquals(2, captured.size());
        assertEquals("/api/ocr-base64", captured.get(0).path());
        assertEquals("/api/face-compare-base64", captured.get(1).path());
        for (CapturedRequest request : captured) {
            assertEquals(KynectIdentityClient.sign("secret-key-1", request.json()),
                request.header("sign"), "sign必须覆盖实际发送的JSON原文");
        }
    }

    @Test
    void chromaUsesIndependentAccountAndRetriesOnlyAlternateSignature() {
        responses.add(new StubResponse(200, "{\"code\":\"4005\",\"msg\":\"Authentication failed\"}"));
        responses.add(new StubResponse(200, "{\"code\":\"2000\",\"req_id\":\"R2\","
            + "\"data\":{\"liveness_status\":\"ok\",\"best_frame_image\":\"data:image/jpeg;base64,AA==\"}}"));
        KynectResponse response = client.chromaLivenessResult("V1", "provider-request-1");
        assertTrue(response.success());
        assertEquals("ok", response.data().get("liveness_status").asText());
        List<CapturedRequest> captured = List.copyOf(requests);
        assertEquals(2, captured.size());
        assertEquals(captured.get(0).json(), captured.get(1).json(), "重试必须发送同一请求体");
        assertNotEquals(captured.get(0).header("sign"), captured.get(1).header("sign"));
        assertEquals("chroma-acct-1", captured.get(0).header("account_id"));
        assertEquals("chroma-acct-1", captured.get(1).header("account_id"));
        assertTrue(captured.get(0).json().contains("\"return_best_image\":\"Y\""));
        assertEquals(KynectIdentityClient.sign("chroma-secret-1", captured.get(0).json()),
            captured.get(0).header("sign"));
        assertEquals(KynectIdentityClient.sign("chroma-secret-1",
            "{\"biz_num\":\"V1\",\"request_id\":\"provider-request-1\"}"), captured.get(1).header("sign"));
    }

    @Test
    void oauthTokenIsCachedSeparatelyAndRefreshedAfterExpiryWithoutExposingCredentials() {
        responses.add(new StubResponse(200, "{\"code\":\"2000\",\"data\":{\"token\":\"token-1\"}}"));
        responses.add(new StubResponse(200, "{\"code\":\"2000\",\"data\":{\"token\":\"token-2\"}}"));
        String first = client.hostedLivenessUrl("V1");
        String cached = client.hostedLivenessUrl("V1");
        assertEquals(first, cached);
        assertEquals(1, requests.size());
        CapturedRequest oauth = requests.get(0);
        assertEquals("/api/oauth", oauth.path());
        assertEquals("{\"account_id\":\"chroma-acct-1\",\"app_key\":\"chroma-secret-1\"}", oauth.json());
        assertNull(oauth.header("authorize"), "OAuth不计sign且不复用业务签名头");
        assertTrue(first.contains("/static/index.html#/colorful?account_id=chroma-acct-1&token=token-1"));
        assertTrue(first.contains("return_url=https%3A%2F%2Fshop.example%2Fcredit%2Fidentity%2Fkynect%2Freturn"));
        assertFalse(first.contains("chroma-secret-1"));
        assertFalse(first.contains("app_key"));
        clock.advance(Duration.ofMinutes(56));
        String refreshed = client.hostedLivenessUrl("V1");
        assertTrue(refreshed.contains("token=token-2"));
        assertEquals(2, requests.size());
    }

    @Test
    void protocolFailuresExposeOnlySafeCodes() {
        responses.add(new StubResponse(500, "sensitive provider body token=do-not-return"));
        KynectProtocolException error = assertThrows(KynectProtocolException.class,
            () -> client.ocr(new byte[]{1, 2, 3}, "front.jpg", "image/jpeg"));
        assertEquals("KYNECT_HTTP_500", error.code());
        assertEquals("KYNECT_HTTP_500", error.getMessage());
        assertFalse(error.getMessage().contains("sensitive"));
        responses.add(new StubResponse(200, "{\"code\":\"5001\",\"msg\":\"not found\"}"));
        KynectResponse response = client.ocrBase64("AA==", null);
        assertFalse(response.success());
        assertEquals("5001", response.code());
        assertNotNull(response.message());
    }

    private CapturedRequest onlyRequest() {
        assertEquals(1, requests.size());
        return requests.get(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        byte[] requestBody = exchange.getRequestBody().readAllBytes();
        Map<String, String> headers = exchange.getRequestHeaders().entrySet().stream()
            .collect(Collectors.toMap(entry -> entry.getKey().toLowerCase(java.util.Locale.ROOT),
                entry -> entry.getValue().get(0), (left, right) -> right));
        requests.add(new CapturedRequest(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
            headers, requestBody));
        StubResponse response = responses.poll();
        if (response == null) {
            response = new StubResponse(599, "{\"code\":\"599\"}");
        }
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(response.status(), response.body().getBytes(StandardCharsets.UTF_8).length);
        exchange.getResponseBody().write(response.body().getBytes(StandardCharsets.UTF_8));
        exchange.close();
    }

    private record StubResponse(int status, String body) {
    }

    private record CapturedRequest(String method, String path, Map<String, String> headers, byte[] body) {
        String header(String name) {
            return headers.get(name);
        }

        String json() {
            return new String(body, StandardCharsets.UTF_8);
        }
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
