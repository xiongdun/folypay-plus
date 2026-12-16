package com.folypay.risk.core.evidence;

/**
 * 决策报文分层存储端口。
 */
public interface EvidencePayloadStorage {

    /**
     * 小报文写入 DB，大报文使用 AES 加密后写入对象存储。
     *
     * @param decisionId 决策编号
     * @param attemptNo 技术尝试号
     * @param payloadType 报文类型
     * @param content 明文内容
     * @return 存储位置、明文哈希及摘要
     */
    StoredEvidencePayload store(Long decisionId, Integer attemptNo, String payloadType, String content);

    /**
     * 读取报文并验证明文 SHA-256，任何篡改均拒绝返回内容。
     *
     * @param storageType DB 或 OSS
     * @param uri 对象 URI
     * @param inlineContent DB 内联内容
     * @param expectedHash 同事务保存的明文哈希
     * @return 验证后的明文
     */
    String load(String storageType, String uri, String inlineContent, String expectedHash);
}
