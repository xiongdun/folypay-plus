package com.folypay.credit.core.identity;

import com.folypay.common.oss.factory.OssFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** 复用common-oss预签名能力，数据库中不保存生成的临时URL。 */
@Component
public class OssIdentityEvidenceStorage implements IdentityEvidenceStorage {

    @Override
    public String createTemporaryUrl(String resourceRef, Duration ttl) {
        return OssFactory.instance().presignGetUrl(resourceRef.substring("oss://".length()), ttl);
    }
}
