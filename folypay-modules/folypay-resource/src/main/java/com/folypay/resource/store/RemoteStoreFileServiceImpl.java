package com.folypay.resource.store;

import com.folypay.resource.api.RemoteStoreFileService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Service;

/** 门店短期影像 URL 远程提供方。 */
@Service
@DubboService
@RequiredArgsConstructor
public class RemoteStoreFileServiceImpl implements RemoteStoreFileService {
    private final StoreEvidenceFileService fileService;

    @Override
    public String createTemporaryUrl(String uploadSession, String orderNo, String resourceRef) {
        return fileService.createTemporaryUrl(uploadSession, orderNo, resourceRef);
    }
}
