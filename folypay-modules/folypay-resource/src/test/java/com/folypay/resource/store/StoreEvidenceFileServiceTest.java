package com.folypay.resource.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.api.RemoteStoreEmployeeService;
import com.folypay.mall.api.domain.store.RemoteStoreUploadSessionVo;
import com.folypay.resource.api.domain.store.RemoteStoreEvidenceFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class StoreEvidenceFileServiceTest {
    @Mock
    private RemoteStoreEmployeeService remoteService;
    private MemoryAccessStore accessStore;
    private CapturingFileService service;

    @BeforeEach
    void setUp() {
        accessStore = new MemoryAccessStore();
        service = new CapturingFileService(accessStore);
        ReflectionTestUtils.setField(service, "remoteStoreEmployeeService", remoteService);
        ReflectionTestUtils.setField(service, "encryptionKey", "1234567890123456");
        ReflectionTestUtils.setField(service, "publicGatewayBaseUrl", "");
    }

    @Test
    void uploadRequiresBoundSessionAndStoresOnlyCiphertext() throws Exception {
        when(remoteService.validateUploadSession("session", "MO1", "FILE_UPLOAD"))
            .thenReturn(session("FILE_UPLOAD"));
        byte[] png = png();
        MockMultipartFile file = new MockMultipartFile("file", "evidence.png", "image/png", png);
        RemoteStoreEvidenceFile result = service.upload(file, "session", "MO1", "STAMP");
        assertTrue(result.getResourceRef().startsWith("oss://store/evidence/MO1/"));
        assertTrue(result.getResourceRef().matches("oss://store/evidence/MO1/STAMP/[0-9a-f]{32}\\.enc"));
        assertNotEquals(new String(png, StandardCharsets.ISO_8859_1),
            new String(service.stored, StandardCharsets.ISO_8859_1));
        assertEquals(HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(png)),
            result.getSha256());
    }

    @Test
    void authorizedAccessReturnsControlledShortLivedNonOssUrlAndDecryptsContent() throws Exception {
        byte[] png = png();
        String resourceRef = upload("session", png, "evidence.png", "image/png");
        when(remoteService.validateUploadSession("session", "MO1", "FILE_READ")).thenReturn(session("FILE_READ"));

        String url = service.createTemporaryUrl("session", "MO1", resourceRef);
        assertTrue(url.startsWith("/resource/store/upload/files/content?"));
        assertTrue(url.contains("mallOrderNo=MO1&key="));
        assertFalse(url.contains("oss://"));
        String key = keyFromUrl(url);
        assertTrue(key.matches("[A-Za-z0-9_-]{43}"));
        assertEquals(Duration.ofMinutes(5), accessStore.ttlOf(key));

        StoreEvidenceFileService.StoreEvidenceContent content = service.readAuthorizedContent("MO1", key);
        assertArrayEquals(png, content.content());
        assertEquals("image/png", content.contentType());
    }

    @Test
    void workbenchUrlUsesConfiguredGatewayBaseAndReturnsJpegContentType() throws Exception {
        byte[] jpeg = jpeg();
        String resourceRef = upload("session", jpeg, "evidence.jpg", "image/jpeg");
        ReflectionTestUtils.setField(service, "publicGatewayBaseUrl", "https://public.example.test/");
        when(remoteService.validateWorkbenchFileAccess(10L, 2L, "MO1", resourceRef)).thenReturn(true);

        String url = service.createWorkbenchTemporaryUrl(10L, 2L, "MO1", resourceRef);
        assertTrue(url.startsWith(
            "https://public.example.test/resource/store/upload/files/content?mallOrderNo=MO1&key="));
        assertFalse(url.contains("oss://"));
        StoreEvidenceFileService.StoreEvidenceContent content =
            service.readAuthorizedContent("MO1", keyFromUrl(url));
        assertArrayEquals(jpeg, content.content());
        assertEquals("image/jpeg", content.contentType());
    }

    @Test
    void contentEndpointReturnsPlaintextImageWithNoStoreHeaders() throws Exception {
        byte[] png = png();
        String resourceRef = upload("session", png, "evidence.png", "image/png");
        when(remoteService.validateUploadSession("session", "MO1", "FILE_READ")).thenReturn(session("FILE_READ"));
        String key = keyFromUrl(service.createTemporaryUrl("session", "MO1", resourceRef));

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new StoreEvidenceFileController(service)).build();
        mvc.perform(get("/store/upload/files/content").param("mallOrderNo", "MO1").param("key", key))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.IMAGE_PNG))
            .andExpect(content().bytes(png))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
            .andExpect(header().string(HttpHeaders.PRAGMA, "no-cache"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void invalidCrossOrderAndExpiredKeysAreRejected() throws Exception {
        byte[] png = png();
        String resourceRef = upload("session", png, "evidence.png", "image/png");
        when(remoteService.validateUploadSession("session", "MO1", "FILE_READ")).thenReturn(session("FILE_READ"));
        String key = keyFromUrl(service.createTemporaryUrl("session", "MO1", resourceRef));

        assertThrows(ServiceException.class, () -> service.readAuthorizedContent("MO1", "not-a-real-key"));
        assertThrows(ServiceException.class, () -> service.readAuthorizedContent("MO2", key));
        assertThrows(ServiceException.class, () -> service.readAuthorizedContent("MO1", key + "tampered"));
        accessStore.advance(Duration.ofMinutes(5).plusMillis(1));
        assertThrows(ServiceException.class, () -> service.readAuthorizedContent("MO1", key));
    }

    @Test
    void invalidSessionFakeImageAndCrossOrderAuthorizationAreRejectedWithoutStoringOrIssuingKey() throws Exception {
        when(remoteService.validateUploadSession("bad", "MO1", "FILE_UPLOAD"))
            .thenReturn(new RemoteStoreUploadSessionVo());
        assertThrows(ServiceException.class, () -> service.upload(
            new MockMultipartFile("file", "evidence.png", "image/png", png()), "bad", "MO1", "STAMP"));

        when(remoteService.validateUploadSession("session", "MO1", "FILE_UPLOAD"))
            .thenReturn(session("FILE_UPLOAD"));
        assertThrows(ServiceException.class, () -> service.upload(
            new MockMultipartFile("file", "fake.png", "image/png", "not-an-image".getBytes(StandardCharsets.UTF_8)),
            "session", "MO1", "STAMP"));
        assertEquals(0, service.storeCalls);

        when(remoteService.validateUploadSession("session", "MO1", "FILE_READ")).thenReturn(session("FILE_READ"));
        assertThrows(ServiceException.class, () -> service.createTemporaryUrl("session", "MO1",
            "oss://store/evidence/OTHER/private.enc"));
        when(remoteService.validateWorkbenchFileAccess(10L, 2L, "MO1",
            "oss://store/evidence/MO1/private.enc")).thenReturn(false);
        assertThrows(ServiceException.class, () -> service.createWorkbenchTemporaryUrl(10L, 2L, "MO1",
            "oss://store/evidence/MO1/private.enc"));
        assertEquals(0, accessStore.size());
    }

    private RemoteStoreUploadSessionVo session(String... actions) {
        RemoteStoreUploadSessionVo session = new RemoteStoreUploadSessionVo();
        session.setValid(true);
        session.setOrderNo("MO1");
        session.setActions(Set.of(actions));
        return session;
    }

    private String upload(String uploadSession, byte[] content, String fileName, String contentType) {
        when(remoteService.validateUploadSession(uploadSession, "MO1", "FILE_UPLOAD"))
            .thenReturn(session("FILE_UPLOAD"));
        RemoteStoreEvidenceFile result = service.upload(
            new MockMultipartFile("file", fileName, contentType, content), uploadSession, "MO1", "STAMP");
        return result.getResourceRef();
    }

    private static String keyFromUrl(String url) {
        Matcher matcher = Pattern.compile("[?&]key=([^&]+)").matcher(url);
        assertTrue(matcher.find(), "受控 URL 缺少 key");
        return URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
    }

    private static byte[] png() {
        return withSignature(new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a},
            "offline-png-content".getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] jpeg() {
        return withSignature(new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff}, "offline-jpeg-content".getBytes(
            StandardCharsets.UTF_8));
    }

    private static byte[] withSignature(byte[] signature, byte[] content) {
        byte[] result = Arrays.copyOf(signature, signature.length + content.length);
        System.arraycopy(content, 0, result, signature.length, content.length);
        return result;
    }

    private static class CapturingFileService extends StoreEvidenceFileService {
        private final Map<String, byte[]> objects = new HashMap<>();
        private byte[] stored;
        private int storeCalls;

        CapturingFileService(StoreEvidenceAccessStore accessStore) {
            super(accessStore);
        }

        @Override
        protected void store(String key, byte[] encrypted) {
            storeCalls++;
            stored = encrypted;
            objects.put(key, encrypted.clone());
        }

        @Override
        protected byte[] load(String key) {
            byte[] value = objects.get(key);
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
            if (entry == null || !now.isBefore(entry.expiresAt())) {
                return null;
            }
            return entry.access();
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
