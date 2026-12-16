package com.folypay.risk.core.evidence;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.config.properties.RiskEvidenceProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 全程内存对象存储的离线分层与篡改测试，不访问 OSS 或网络。
 */
@DisplayName("决策大报文分层存储")
class TieredEvidencePayloadStorageTest {

    private static final String KEY = "0123456789abcdef";

    private InMemoryObjectStorage objectStorage;
    private TieredEvidencePayloadStorage storage;

    @BeforeEach
    void setUp() {
        RiskEvidenceProperties properties = new RiskEvidenceProperties();
        properties.setLargePayloadThresholdBytes(64);
        properties.setEncryptionKey(KEY);
        objectStorage = new InMemoryObjectStorage();
        storage = new TieredEvidencePayloadStorage(objectStorage, properties);
    }

    @Test
    @DisplayName("小报文保持 DB，大型请求和模型输入加密后进入对象存储")
    void shouldKeepSmallPayloadInDbAndEncryptLargePayloads() {
        StoredEvidencePayload small = storage.store(1L, 1, "REQUEST", "{\"small\":true}");
        assertTrue(objectStorage.objects.isEmpty());
        String largeRequest = "{\"sensitive\":\"" + "request".repeat(40) + "\"}";
        String largeModelInput = "{\"values\":\"" + "model".repeat(40) + "\"}";
        StoredEvidencePayload request = storage.store(1L, 1, "REQUEST", largeRequest);
        StoredEvidencePayload model = storage.store(1L, 1, "MODEL_INPUT_1", largeModelInput);

        assertAll(
            () -> assertEquals("DB", small.storageType()),
            () -> assertEquals("N", small.encryptionFlag()),
            () -> assertEquals("OSS", request.storageType()),
            () -> assertEquals("OSS", model.storageType()),
            () -> assertEquals("Y", request.encryptionFlag()),
            () -> assertEquals("Y", model.encryptionFlag()),
            () -> assertEquals(64, request.hash().length()),
            () -> assertEquals(64, model.hash().length()),
            () -> assertFalse(request.summary().contains("requestrequest")),
            () -> assertEquals(largeRequest, storage.load(request.storageType(), request.uri(), request.summary(), request.hash())),
            () -> assertEquals(largeModelInput, storage.load(model.storageType(), model.uri(), model.summary(), model.hash()))
        );
        String ciphertext = new String(objectStorage.objects.get(request.uri()), StandardCharsets.UTF_8);
        assertFalse(ciphertext.contains("requestrequest"));
    }

    @Test
    @DisplayName("DB 内联内容和 OSS 密文被替换后均无法通过明文哈希校验")
    void shouldDetectDbAndObjectTampering() {
        StoredEvidencePayload db = storage.store(2L, 1, "REQUEST", "original");
        assertThrows(ServiceException.class,
            () -> storage.load("DB", "", "tampered", db.hash()));

        String original = "sensitive-".repeat(30);
        StoredEvidencePayload oss = storage.store(2L, 1, "MODEL_INPUT_1", original);
        String replacement = EncryptUtils.encryptByAes("tampered-".repeat(30), KEY);
        objectStorage.objects.put(oss.uri(), replacement.getBytes(StandardCharsets.UTF_8));

        ServiceException error = assertThrows(ServiceException.class,
            () -> storage.load("OSS", oss.uri(), oss.summary(), oss.hash()));
        assertTrue(error.getMessage().contains("哈希校验失败"));
    }

    private static final class InMemoryObjectStorage implements EvidenceObjectStorage {
        private final Map<String, byte[]> objects = new ConcurrentHashMap<>();

        @Override
        public String put(String objectKey, byte[] content) {
            String uri = "memory://" + objectKey;
            objects.put(uri, content.clone());
            return uri;
        }

        @Override
        public byte[] get(String uri) {
            byte[] content = objects.get(uri);
            if (content == null) {
                throw new ServiceException("内存证据对象不存在");
            }
            return content.clone();
        }
    }
}
