package com.folypay.auth.store;

import com.folypay.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Redis 实现支持多实例登录与一次性选店，Redis 键只包含上下文哈希。 */
@Component
public class RedisStoreLoginContextStore implements StoreLoginContextStore {
    private static final String PREFIX = "store:login-context:";

    @Override
    public void save(String contextHash, StoreLoginContext context, Duration ttl) {
        RedisUtils.setCacheObject(PREFIX + contextHash, context, ttl);
    }

    @Override
    public StoreLoginContext get(String contextHash) {
        return RedisUtils.getCacheObject(PREFIX + contextHash);
    }

    @Override
    public StoreLoginContext consume(String contextHash) {
        return RedisUtils.getClient().<StoreLoginContext>getBucket(PREFIX + contextHash).getAndDelete();
    }
}
