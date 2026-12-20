package com.folypay.auth.store;

import java.time.Duration;

/** 可过期的门店临时上下文存储。 */
public interface StoreLoginContextStore {
    void save(String contextHash, StoreLoginContext context, Duration ttl);

    StoreLoginContext get(String contextHash);

    StoreLoginContext consume(String contextHash);
}
