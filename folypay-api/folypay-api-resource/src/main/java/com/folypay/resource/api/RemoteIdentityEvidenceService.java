package com.folypay.resource.api;

import com.folypay.resource.api.domain.RemoteInstallmentFile;

/**
 * 身份供应商所需的受控证据边界。仅由 credit 内部调用，不暴露公网接口。
 */
public interface RemoteIdentityEvidenceService {

    /** 按客户、订单与身份证据引用读取解密后的影像字节；不返回或记录永久地址。 */
    byte[] readIdentityEvidence(String resourceRef, Long customerId, String mallOrderNo);

    /** 加密保存供应商原始响应或活体最佳帧，返回受控引用和哈希。 */
    RemoteInstallmentFile storeIdentityEvidence(Long customerId, String mallOrderNo, byte[] content,
                                                  String evidenceType);
}
