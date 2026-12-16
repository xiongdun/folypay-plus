package com.folypay.risk.core.evidence;

/**
 * 一份证据报文的存储结果；hash 始终针对明文计算。
 *
 * @param storageType DB 或 OSS
 * @param uri OSS 密文 URI，DB 存储时为空字符串
 * @param hash 明文 SHA-256
 * @param encryptionFlag 是否加密(Y/N)
 * @param summary 小型 DB 原文或大型报文的不敏感摘要
 */
public record StoredEvidencePayload(
    String storageType,
    String uri,
    String hash,
    String encryptionFlag,
    String summary
) {
}
