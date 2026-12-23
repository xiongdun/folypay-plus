package com.folypay.credit.core.identity;

import com.folypay.common.oss.factory.OssFactory;
import com.folypay.resource.api.RemoteIdentityEvidenceService;
import com.folypay.resource.api.domain.RemoteInstallmentFile;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** 复用common-oss预签名能力，数据库中不保存生成的临时URL。 */
@Component
public class OssIdentityEvidenceStorage implements IdentityEvidenceStorage {

    @DubboReference(timeout = 3000, retries = 0)
    private RemoteIdentityEvidenceService remoteIdentityEvidenceService;

    @Override
    public String createTemporaryUrl(String resourceRef, Duration ttl) {
        return OssFactory.instance().presignGetUrl(resourceRef.substring("oss://".length()), ttl);
    }

    @Override
    public byte[] readEvidence(String resourceRef, Long customerId, String mallOrderNo) {
        return remoteIdentityEvidenceService.readIdentityEvidence(resourceRef, customerId, mallOrderNo);
    }

    @Override
    public StoredIdentityEvidence storeEvidence(Long customerId, String mallOrderNo, byte[] content,
                                                String evidenceType) {
        RemoteInstallmentFile stored = remoteIdentityEvidenceService.storeIdentityEvidence(
            customerId, mallOrderNo, content, evidenceType);
        return new StoredIdentityEvidence(stored.getEvidenceResourceRef(), stored.getEvidenceSha256());
    }
}
