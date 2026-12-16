package com.folypay.risk.core.evidence;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.config.properties.RiskEvidenceProperties;
import com.folypay.risk.domain.RiskDecisionArchive;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 完整决策证据归档的 AES 编解码与明文哈希校验。
 */
@Component
@RequiredArgsConstructor
public class DecisionArchiveCodec {

    private final JsonMapper jsonMapper;
    private final RiskEvidenceProperties properties;

    /** 序列化并加密完整证据。 */
    public EncodedArchive encode(DecisionEvidence evidence) {
        String plaintext = jsonMapper.writeValueAsString(evidence);
        return new EncodedArchive(EncryptUtils.encryptByAes(plaintext, encryptionKey()),
            EncryptUtils.encryptBySha256(plaintext));
    }

    /** 解密并验证明文哈希后恢复完整证据。 */
    public DecisionEvidence decode(RiskDecisionArchive archive) {
        String plaintext = EncryptUtils.decryptByAes(archive.getArchivePayload(), encryptionKey());
        if (!archive.getPayloadHash().equalsIgnoreCase(EncryptUtils.encryptBySha256(plaintext))) {
            throw new ServiceException("归档证据哈希校验失败，内容可能已被篡改");
        }
        return jsonMapper.readValue(plaintext, DecisionEvidence.class);
    }

    private String encryptionKey() {
        if (StringUtils.isBlank(properties.getEncryptionKey())) {
            throw new ServiceException("归档证据必须配置 risk.evidence.encryption-key");
        }
        return properties.getEncryptionKey();
    }

    /** 加密内容及对应明文哈希。 */
    public record EncodedArchive(String ciphertext, String plaintextHash) {
    }
}
