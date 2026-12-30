package com.folypay.mall.evidence.service;

import com.folypay.resource.api.RemoteOrderEvidenceFileService;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;

/** 调用 resource 为已授权订单影像签发短期预览地址。 */
@Service
public class OrderEvidencePreviewClient {

    @DubboReference(check = false, timeout = 5000, retries = 0)
    private RemoteOrderEvidenceFileService remoteOrderEvidenceFileService;

    public String createPreviewUrl(String mallOrderNo, String resourceRef) {
        return remoteOrderEvidenceFileService.createPreviewUrl(mallOrderNo, resourceRef);
    }
}
