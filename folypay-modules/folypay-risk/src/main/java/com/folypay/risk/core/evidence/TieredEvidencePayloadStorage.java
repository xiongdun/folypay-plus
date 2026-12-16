package com.folypay.risk.core.evidence;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.config.properties.RiskEvidenceProperties;
import com.folypay.risk.enums.FinalFlag;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * 默认 DB、大报文加密 OSS 的统一实现；读取时同时覆盖 DB 与 OSS 的明文哈希校验。
 */
@Service
@RequiredArgsConstructor
public class TieredEvidencePayloadStorage implements EvidencePayloadStorage {

    private final EvidenceObjectStorage objectStorage;
    private final RiskEvidenceProperties properties;

    @Override
    public StoredEvidencePayload store(Long decisionId, Integer attemptNo, String payloadType, String content) {
        if (decisionId == null || attemptNo == null || StringUtils.isBlank(payloadType) || content == null) {
            throw new ServiceException("证据报文存储参数不完整");
        }
        byte[] plainBytes = content.getBytes(StandardCharsets.UTF_8);
        String hash = EncryptUtils.encryptBySha256(content);
        if (plainBytes.length <= properties.getLargePayloadThresholdBytes()) {
            return new StoredEvidencePayload("DB", "", hash, FinalFlag.N.getCode(), content);
        }
        String ciphertext = EncryptUtils.encryptByAes(content, encryptionKey());
        String objectKey = "risk/decision/" + decisionId + "/" + attemptNo + "/" + payloadType + "-" + hash + ".json";
        String uri = objectStorage.put(objectKey, ciphertext.getBytes(StandardCharsets.UTF_8));
        String summary = "{\"storage\":\"OSS\",\"bytes\":" + plainBytes.length + ",\"sha256\":\"" + hash + "\"}";
        return new StoredEvidencePayload("OSS", uri, hash, FinalFlag.Y.getCode(), summary);
    }

    @Override
    public String load(String storageType, String uri, String inlineContent, String expectedHash) {
        if (StringUtils.isBlank(expectedHash)) {
            throw new ServiceException("证据报文哈希缺失，拒绝读取");
        }
        String plaintext;
        if ("DB".equals(storageType)) {
            plaintext = inlineContent;
        } else if ("OSS".equals(storageType)) {
            byte[] ciphertext = objectStorage.get(uri);
            plaintext = EncryptUtils.decryptByAes(new String(ciphertext, StandardCharsets.UTF_8), encryptionKey());
        } else {
            throw new ServiceException("未知证据存储类型: " + storageType);
        }
        if (plaintext == null || !expectedHash.equalsIgnoreCase(EncryptUtils.encryptBySha256(plaintext))) {
            throw new ServiceException("证据报文哈希校验失败，内容可能已被篡改");
        }
        return plaintext;
    }

    private String encryptionKey() {
        if (StringUtils.isBlank(properties.getEncryptionKey())) {
            throw new ServiceException("大型或归档证据必须配置 risk.evidence.encryption-key");
        }
        return properties.getEncryptionKey();
    }
}
