package com.folypay.credit.core.impl;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.identity.IdentityEvidenceStorage;
import com.folypay.credit.core.identity.IdentityProviderResult;
import com.folypay.credit.core.identity.StoredIdentityEvidence;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 真实适配器通过本地HTTP桩验证结果映射和受控证据保存，不接触真实供应商。 */
class KynectIdentityVerificationProviderTest {

    private HttpServer server;
    private final Queue<String> responses = new ConcurrentLinkedQueue<>();
    private final List<String> paths = new ArrayList<>();
    private CreditIdentityProperties properties;
    private MemoryEvidenceStorage storage;
    private KynectIdentityVerificationProvider provider;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        properties = new CreditIdentityProperties();
        properties.setProvider("kynect");
        CreditIdentityProperties.Kynect kynect = properties.getKynect();
        kynect.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        kynect.setAccountId("acct");
        kynect.setAppKey("key");
        kynect.setChromaAccountId("chroma-acct");
        kynect.setChromaAppKey("chroma-key");
        kynect.setReturnUrl("https://shop.example/credit/integration/identity/kynect/return");
        kynect.setTokenTtl(Duration.ofMinutes(55));
        kynect.setTokenRefreshSkewSeconds(120L);
        storage = new MemoryEvidenceStorage();
        provider = new KynectIdentityVerificationProvider(properties, storage, null);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void hostedLivenessStartAndQueryPersistEncryptedCaptureReference() {
        responses.add("{\"code\":\"2000\",\"data\":{\"token\":\"hosted-token\"}}");
        RemoteIdentityVerificationBo start = request("V-LIVE", "LIVENESS");
        IdentityProviderResult started = provider.start(start);
        assertEquals("PROCESSING", started.getStatus());
        assertTrue(started.getActionUrl().contains("account_id=chroma-acct"));
        assertTrue(started.getActionUrl().contains("token=hosted-token"));
        assertFalse(started.getActionUrl().contains("chroma-key"));
        assertTrue(storage.stored.isEmpty());

        byte[] capture = "best-frame-bytes".getBytes(StandardCharsets.UTF_8);
        responses.add("{\"code\":\"2000\",\"req_id\":\"provider-req-1\",\"data\":"
            + "{\"liveness_status\":\"ok\",\"best_frame_image\":\"data:image/jpeg;base64,"
            + Base64.getEncoder().encodeToString(capture) + "\"}}");
        CreditIdentityVerification verification = new CreditIdentityVerification();
        verification.setVerificationRequestId("V-LIVE");
        verification.setVerificationType("LIVENESS");
        verification.setCustomerId(1L);
        verification.setMallOrderNo("MO1");
        verification.setProviderRequestId("provider-session-1");
        IdentityProviderResult queried = provider.query(verification);

        assertEquals("PASS", queried.getStatus());
        assertTrue(queried.isProviderDecided());
        assertNotNull(queried.getCaptureResourceRef());
        assertEquals(DigestUtil.sha256Hex(capture), queried.getCaptureSha256());
        assertNotNull(queried.getRawResponseRef());
        assertEquals(1, storage.stored.stream().filter(item -> "LIVENESS_CAPTURE".equals(item.type())).count());
        assertEquals(1, storage.stored.stream().filter(item -> "IDENTITY_PROVIDER_RESPONSE".equals(item.type())).count());
        assertEquals(List.of("/api/oauth", "/api/chroma-liveness/h5-lite-result"), paths);
    }

    @Test
    void ocrReadsDecryptedEvidenceAndStoresRawResponseAsControlledReference() {
        responses.add("{\"code\":\"2000\",\"msg\":\"ok\",\"req_id\":\"ocr-req-1\",\"data\":"
            + "{\"document_type\":\"INE\",\"fields_info\":[{\"field\":\"full_name\",\"value\":\"Ana\"},"
            + "{\"field\":\"personal_number\",\"value\":\"ABC123\"}]}}");
        IdentityProviderResult result = provider.start(request("V-OCR", "OCR"));
        assertEquals("PASS", result.getStatus());
        assertEquals("ocr-req-1", result.getProviderRequestId());
        assertEquals(2, result.getOcrFields().size());
        assertNull(result.getOcrFields().get(0).getConfidence(), "供应商未返回置信度时不得伪造");
        assertEquals("Ana", result.getOcrFields().get(0).getFieldValue());
        assertNotNull(result.getRawResponseRef());
        assertEquals(1, storage.stored.size());
        assertEquals("IDENTITY_PROVIDER_RESPONSE", storage.stored.get(0).type());
        assertTrue(new String(storage.stored.get(0).content(), StandardCharsets.UTF_8).contains("ocr-req-1"));
    }

    private RemoteIdentityVerificationBo request(String verificationRequestId, String type) {
        RemoteIdentityVerificationBo request = new RemoteIdentityVerificationBo();
        request.setVerificationRequestId(verificationRequestId);
        request.setVerificationType(type);
        request.setCustomerId(1L);
        request.setCreditApplyNo("CA1");
        request.setMallOrderNo("MO1");
        if ("OCR".equals(type)) {
            request.setEvidenceResourceRef("oss://credit/identity/1/MO1/front.enc");
            request.setEvidenceSha256(DigestUtil.sha256Hex("encrypted-reference"));
            request.setDocumentHash(DigestUtil.sha256Hex("document-v1"));
        }
        return request;
    }

    private void handle(HttpExchange exchange) throws IOException {
        paths.add(exchange.getRequestURI().getPath());
        exchange.getRequestBody().readAllBytes();
        String body = responses.poll();
        if (body == null) {
            body = "{\"code\":\"599\"}";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static final class MemoryEvidenceStorage implements IdentityEvidenceStorage {
        private final AtomicInteger sequence = new AtomicInteger();
        private final List<Stored> stored = new ArrayList<>();

        @Override
        public String createTemporaryUrl(String resourceRef, Duration ttl) {
            return "https://signed.invalid/" + ttl;
        }

        @Override
        public byte[] readEvidence(String resourceRef, Long customerId, String mallOrderNo) {
            return "decrypted-identity-image".getBytes(StandardCharsets.UTF_8);
        }

        @Override
        public StoredIdentityEvidence storeEvidence(Long customerId, String mallOrderNo, byte[] content,
                                                     String evidenceType) {
            stored.add(new Stored(DigestUtil.sha256Hex(content), content.clone(), evidenceType));
            return new StoredIdentityEvidence("oss://credit/identity/" + customerId + "/" + mallOrderNo + "/"
                + sequence.incrementAndGet() + ".enc", DigestUtil.sha256Hex(content));
        }
    }

    private record Stored(String hash, byte[] content, String type) {
    }
}
