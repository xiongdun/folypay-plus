package org.dromara.common.bus.redis;

import org.redisson.api.RedissonClient;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

/**
 * Basic Redis bus health indicator.
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class RedisBusHealthIndicator implements HealthIndicator {

    private final RedissonClient redissonClient;

    /**
     * redis bus health indicator
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public RedisBusHealthIndicator(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    /**
     * health
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Health health() {
        try {
            redissonClient.getBucket("spring:cloud:bus:health").isExists();
            return Health.up().withDetail("binder", "redis-stream").build();
        } catch (Exception e) {
            return Health.down(e).withDetail("binder", "redis-stream").build();
        }
    }

}
