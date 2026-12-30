package com.folypay.resource.evidence;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.resource.store.StoreEvidenceAccess;
import com.folypay.resource.store.StoreEvidenceAccessStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderEvidenceFileServiceTest {
    private static final String ORDER_NO = "MSED7F7583FA10E22673AC0C8F";
    private static final String INSTALLMENT_KEY = "1234567890123456";
    private static final String STORE_KEY = "6543210987654321";

    private MemoryAccessStore accessStore;
    private CapturingService service;

    @BeforeEach
    void setUp() {
        accessStore = new MemoryAccessStore();
        service = new CapturingService(accessStore);
        ReflectionTestUtils.setField(service, "installmentEncryptionKey", INSTALLMENT_KEY);
        ReflectionTestUtils.setField(service, "storeEncryptionKey", STORE_KEY);
        ReflectionTestUtils.setField(service, "publicGatewayBaseUrl", "");
    }

    @Test
    void creditIdentityAndStoreReferencesDecryptWithMatchingKey() throws Exception {
        byte[] png = png();
        byte[] jpeg = jpeg();
        String identityRef = "oss://credit/identity/2138082498131341314/" + ORDER_NO + "/front.enc";
        String contractRef = "oss://credit/contract/2136713434365530114/" + ORDER_NO + "/sign.enc";
        String storeRef = "oss://store/evidence/" + ORDER_NO + "/STAMP/photo.enc";
        service.put(identityRef, png, INSTALLMENT_KEY);
        service.put(contractRef, jpeg, INSTALLMENT_KEY);
        service.put(storeRef, png, STORE_KEY);

        for (String ref : new String[] {identityRef, contractRef, storeRef}) {
            String url = service.createPreviewUrl(ORDER_NO, ref);
            assertTrue(url.startsWith("/resource/order-evidence/files/content?mallOrderNo=" + ORDER_NO + "&key="),
                url);
            assertFalse(url.contains("oss://"));
            String key = keyFromUrl(url);
            assertTrue(key.matches("[A-Za-z0-9_-]{43}"));
            assertEquals(Duration.ofMinutes(5), accessStore.ttlOf(key));
            OrderEvidenceFileService.OrderEvidenceContent content = service.readAuthorizedContent(ORDER_NO, key);
            byte[] expected = storeRef.equals(ref) || identityRef.equals(ref) ? png : jpeg;
            assertArrayEquals(expected, content.content());
            assertEquals(storeRef.equals(ref) || identityRef.equals(ref) ? "image/png" : "image/jpeg",
                content.contentType());
        }
    }

    @Test
    void configuredGatewayBaseIsUsedForPreviewUrl() {
        ReflectionTestUtils.setField(service, "publicGatewayBaseUrl", "https://public.example.test/");
        String ref = "oss://credit/identity/100/" + ORDER_NO + "/front.enc";
        service.put(ref, png(), INSTALLMENT_KEY);
        String url = service.createPreviewUrl(ORDER_NO, ref);
        assertTrue(url.startsWith("https://public.example.test/resource/order-evidence/files/content?mallOrderNo="
            + ORDER_NO + "&key="));
    }

    @Test
    void mockPlaceholderForeignOrderAndArbitraryReferencesAreRejected() {
        assertThrows(ServiceException.class, () -> service.createPreviewUrl(ORDER_NO,
            "oss://credit/identity/mock/2136713434365530114/liveness-capture"));
        assertThrows(ServiceException.class, () -> service.createPreviewUrl(ORDER_NO,
            "oss://credit/identity/100/OTHER-ORDER/front.enc"));
        assertThrows(ServiceException.class, () -> service.createPreviewUrl(ORDER_NO,
            "oss://store/evidence/OTHER-ORDER/STAMP/photo.enc"));
        assertThrows(ServiceException.class, () -> service.createPreviewUrl(ORDER_NO,
            "https://bucket.example.com/photo.png"));
        assertThrows(ServiceException.class, () -> service.createPreviewUrl(ORDER_NO,
            "oss://credit/contract/100/" + ORDER_NO + "/../front.enc"));
        assertEquals(0, accessStore.size());
    }

    @Test
    void expiredCrossOrderAndTamperedKeysAreRejected() throws Exception {
        String ref = "oss://store/evidence/" + ORDER_NO + "/FRONT/photo.enc";
        service.put(ref, png(), STORE_KEY);
        String key = keyFromUrl(service.createPreviewUrl(ORDER_NO, ref));
        assertThrows(ServiceException.class, () -> service.readAuthorizedContent("OTHER", key));
        assertThrows(ServiceException.class, () -> service.readAuthorizedContent(ORDER_NO, key + "x"));
        assertThrows(ServiceException.class, () -> service.readAuthorizedContent(ORDER_NO, "unknown"));
        accessStore.advance(Duration.ofMinutes(5).plusMillis(1));
        assertThrows(ServiceException.class, () -> service.readAuthorizedContent(ORDER_NO, key));
    }

    @Test
    void contentEndpointReturnsPlaintextImageWithNoStoreHeaders() throws Exception {
        byte[] png = png();
        String ref = "oss://credit/identity/100/" + ORDER_NO + "/front.enc";
        service.put(ref, png, INSTALLMENT_KEY);
        String key = keyFromUrl(service.createPreviewUrl(ORDER_NO, ref));

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new OrderEvidenceFileController(service)).build();
        mvc.perform(get("/order-evidence/files/content").param("mallOrderNo", ORDER_NO).param("key", key))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.IMAGE_PNG))
            .andExpect(content().bytes(png))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
            .andExpect(header().string(HttpHeaders.PRAGMA, "no-cache"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    private static String keyFromUrl(String url) {
        Matcher matcher = Pattern.compile("[?&]key=([^&]+)").matcher(url);
        assertTrue(matcher.find(), "受控 URL 缺少 key");
        return URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
    }

    private static byte[] png() {
        byte[] signature = new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        byte[] body = "offline-png".getBytes(StandardCharsets.UTF_8);
        byte[] result = new byte[signature.length + body.length];
        System.arraycopy(signature, 0, result, 0, signature.length);
        System.arraycopy(body, 0, result, signature.length, body.length);
        return result;
    }

    private static byte[] jpeg() {
        byte[] signature = new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff};
        byte[] body = "offline-jpeg".getBytes(StandardCharsets.UTF_8);
        byte[] result = new byte[signature.length + body.length];
        System.arraycopy(signature, 0, result, 0, signature.length);
        System.arraycopy(body, 0, result, signature.length, body.length);
        return result;
    }

    private static class CapturingService extends OrderEvidenceFileService {
        private final Map<String, byte[]> objects = new HashMap<>();

        CapturingService(StoreEvidenceAccessStore accessStore) {
            super(accessStore);
        }

        void put(String resourceRef, byte[] content, String key) {
            String encrypted = EncryptUtils.encryptByAesHex(Base64.getEncoder().encodeToString(content), key);
            objects.put(resourceRef.substring("oss://".length()), encrypted.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        protected byte[] load(String objectKey) {
            byte[] value = objects.get(objectKey);
            if (value == null) {
                throw new IllegalStateException("missing object");
            }
            return value.clone();
        }
    }

    private static class MemoryAccessStore implements StoreEvidenceAccessStore {
        private final Map<String, Entry> values = new HashMap<>();
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        @Override
        public void save(String accessKey, StoreEvidenceAccess access, Duration ttl) {
            values.put(accessKey, new Entry(access, now.plus(ttl), ttl));
        }

        @Override
        public StoreEvidenceAccess get(String accessKey) {
            Entry entry = values.get(accessKey);
            return entry == null || !now.isBefore(entry.expiresAt()) ? null : entry.access();
        }

        Duration ttlOf(String accessKey) {
            return Objects.requireNonNull(values.get(accessKey)).ttl();
        }

        int size() {
            return values.size();
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        private record Entry(StoreEvidenceAccess access, Instant expiresAt, Duration ttl) {
        }
    }
}
