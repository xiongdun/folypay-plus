package com.folypay.credit.core.identity;

import java.time.Duration;

/** 身份证据受控存储边界；明文只在供应商调用期间短暂存在于内存。 */
public interface IdentityEvidenceStorage {

    /** 为已验证归属和权限的oss://引用生成短期下载地址。 */
    String createTemporaryUrl(String resourceRef, Duration ttl);

    /** 按已核验的客户与订单读取解密影像，默认拒绝以保护仅实现URL能力的测试替身。 */
    default byte[] readEvidence(String resourceRef, Long customerId, String mallOrderNo) {
        throw new UnsupportedOperationException("当前证据存储不支持读取解密影像");
    }

    /** 保存供应商原始响应或活体帧的加密证据，默认拒绝。 */
    default StoredIdentityEvidence storeEvidence(Long customerId, String mallOrderNo, byte[] content,
                                                  String evidenceType) {
        throw new UnsupportedOperationException("当前证据存储不支持保存供应商证据");
    }
}
