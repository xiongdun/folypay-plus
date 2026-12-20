package com.folypay.resource.store;

import com.folypay.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Redis 实现短期访问授权，键为不可猜测的随机 key。 */
@Component
public class RedisStoreEvidenceAccessStore implements StoreEvidenceAccessStore {
    private static final String PREFIX = "store:evidence:access:";

    @Override
    public void save(String accessKey, StoreEvidenceAccess access, Duration ttl) {
        RedisUtils.setCacheObject(PREFIX + accessKey, access, ttl);
    }

    @Override
    public StoreEvidenceAccess get(String accessKey) {
        return RedisUtils.getCacheObject(PREFIX + accessKey);
    }
}
