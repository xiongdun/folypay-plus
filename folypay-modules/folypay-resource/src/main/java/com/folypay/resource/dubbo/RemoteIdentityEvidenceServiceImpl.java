package com.folypay.resource.dubbo;

import com.folypay.resource.api.RemoteIdentityEvidenceService;
import com.folypay.resource.api.domain.RemoteInstallmentFile;
import com.folypay.resource.service.AppInstallmentFileService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Service;

/** credit 身份供应商调用所需的内部证据读取与保存提供方。 */
@Service
@DubboService
@RequiredArgsConstructor
public class RemoteIdentityEvidenceServiceImpl implements RemoteIdentityEvidenceService {
    private final AppInstallmentFileService fileService;

    @Override
    public byte[] readIdentityEvidence(String resourceRef, Long customerId, String mallOrderNo) {
        return fileService.readIdentityEvidence(resourceRef, customerId, mallOrderNo);
    }

    @Override
    public RemoteInstallmentFile storeIdentityEvidence(Long customerId, String mallOrderNo, byte[] content,
                                                       String evidenceType) {
        return fileService.storeIdentityEvidence(customerId, mallOrderNo, content, evidenceType);
    }
}
