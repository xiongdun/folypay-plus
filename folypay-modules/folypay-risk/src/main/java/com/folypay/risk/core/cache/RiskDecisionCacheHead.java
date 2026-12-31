package com.folypay.risk.core.cache;

import com.folypay.common.encrypt.utils.EncryptUtils;

/**
 * 指向某代际下冻结制品哈希的可变头指针。头指针只用于定位不可变制品，不保存客户数据。
 */
public record RiskDecisionCacheHead(
    int schemaVersion,
    String kind,
    String objectId,
    String artifactHash,
    long epoch,
    String updatedAt,
    String checksum
) {

    /** 创建带头指针校验摘要的指针。 */
    public static RiskDecisionCacheHead create(int schemaVersion, String kind, String objectId,
                                               String artifactHash, long epoch, String updatedAt) {
        return new RiskDecisionCacheHead(schemaVersion, kind, objectId, artifactHash, epoch, updatedAt,
            checksum(schemaVersion, kind, objectId, artifactHash, epoch, updatedAt));
    }

    /** 校验结构版本、对象归属、代际和完整性。 */
    public boolean isValid(int expectedSchemaVersion, String expectedKind, String expectedObjectId, long expectedEpoch) {
        return schemaVersion == expectedSchemaVersion
            && expectedKind.equals(kind)
            && expectedObjectId.equals(objectId)
            && epoch == expectedEpoch
            && artifactHash != null
            && !artifactHash.isBlank()
            && checksum != null
            && checksum.equals(checksum(schemaVersion, kind, objectId, artifactHash, epoch, updatedAt));
    }

    private static String checksum(int schemaVersion, String kind, String objectId, String artifactHash,
                                   long epoch, String updatedAt) {
        return EncryptUtils.encryptBySha256(String.join("|", String.valueOf(schemaVersion), kind, objectId,
            artifactHash, String.valueOf(epoch), updatedAt == null ? "" : updatedAt));
    }
}
