package com.folypay.resource.evidence;

import com.folypay.resource.api.RemoteOrderEvidenceFileService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Service;

/** 订单影像短期预览地址远程提供方，调用方需先完成订单归属或后台权限校验。 */
@Service
@DubboService
@RequiredArgsConstructor
public class RemoteOrderEvidenceFileServiceImpl implements RemoteOrderEvidenceFileService {

    private final OrderEvidenceFileService fileService;

    @Override
    public String createPreviewUrl(String mallOrderNo, String resourceRef) {
        return fileService.createPreviewUrl(mallOrderNo, resourceRef);
    }
}
