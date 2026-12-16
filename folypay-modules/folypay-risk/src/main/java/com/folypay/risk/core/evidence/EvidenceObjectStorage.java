package com.folypay.risk.core.evidence;

/**
 * 证据密文对象存储端口，生产环境由 common-oss 适配，离线测试可使用内存实现。
 */
public interface EvidenceObjectStorage {

    /**
     * 保存密文字节并返回稳定 URI。
     *
     * @param objectKey 对象键
     * @param content 密文内容
     * @return 对象 URI
     */
    String put(String objectKey, byte[] content);

    /**
     * 按 URI 读取密文字节。
     *
     * @param uri 写入时返回的 URI
     * @return 密文内容
     */
    byte[] get(String uri);
}
