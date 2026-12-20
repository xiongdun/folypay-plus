package com.folypay.resource.api;

/** 门店交付影像的受控远程访问契约。 */
public interface RemoteStoreFileService {

    /** 校验上传会话后为同一订单的影像创建短期访问 URL。 */
    String createTemporaryUrl(String uploadSession, String orderNo, String resourceRef);
}
