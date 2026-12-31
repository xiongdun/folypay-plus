package com.folypay.risk.core.cache;

import com.folypay.common.encrypt.utils.EncryptUtils;

/**
 * Redis 决策制品值信封，所有字段在读取时均参与结构、对象归属和哈希校验。
 *
 * @param schemaVersion 信封结构版本
 * @param kind          制品类型
 * @param objectId      业务对象标识
 * @param artifactHash  业务冻结制品哈希
 * @param payloadHash   序列化负载 SHA-256
 * @param generatedAt   生成时间
 * @param payload       制品 JSON
 */
public record RiskDecisionCacheEnvelope(
    int schemaVersion,
    String kind,
    String objectId,
    String artifactHash,
    String payloadHash,
    String generatedAt,
    String payload
) {

    /** 创建带负载摘要的冻结制品信封。 */
    public static RiskDecisionCacheEnvelope create(int schemaVersion, String kind, String objectId,
                                                    String artifactHash, String generatedAt, String payload) {
        return new RiskDecisionCacheEnvelope(schemaVersion, kind, objectId, artifactHash,
            EncryptUtils.encryptBySha256(payload), generatedAt, payload);
    }

    /** 校验结构版本、对象归属及负载摘要；返回 true 表示可安全反序列化。 */
    public boolean isValid(int expectedSchemaVersion, String expectedKind, String expectedObjectId,
                           String expectedArtifactHash) {
        return schemaVersion == expectedSchemaVersion
            && expectedKind.equals(kind)
            && expectedObjectId.equals(objectId)
            && expectedArtifactHash.equals(artifactHash)
            && payload != null
            && payloadHash != null
            && payloadHash.equals(EncryptUtils.encryptBySha256(payload));
    }
}
