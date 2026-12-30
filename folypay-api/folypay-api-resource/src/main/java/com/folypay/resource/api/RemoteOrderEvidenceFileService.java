package com.folypay.resource.api;

/** 订单影像证据的受控短期访问契约。 */
public interface RemoteOrderEvidenceFileService {

    /** 为已授权订单的受控影像引用签发短期预览地址，不返回永久对象地址。 */
    String createPreviewUrl(String mallOrderNo, String resourceRef);
}
