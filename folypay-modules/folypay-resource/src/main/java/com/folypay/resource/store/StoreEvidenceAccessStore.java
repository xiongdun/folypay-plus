package com.folypay.resource.store;

import java.time.Duration;

/** 可过期的门店影像短期访问授权存储。 */
public interface StoreEvidenceAccessStore {
    void save(String accessKey, StoreEvidenceAccess access, Duration ttl);

    StoreEvidenceAccess get(String accessKey);
}
