package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 决策冻结制品共享缓存配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.decision-cache")
public class RiskDecisionCacheProperties {

    /** 是否启用 Redis 共享决策制品缓存。 */
    private boolean enabled = true;

    /** 缓存键、信封和失效事件的统一版本前缀。 */
    private String keyPrefix = "risk:decision:v1";

    /** 当前缓存信封结构版本。 */
    private int schemaVersion = 1;

    /** 不可变决策制品在 Redis 中的保存时间。 */
    private Duration artifactTtl = Duration.ofHours(24);

    /** 可变制品头指针的保存时间；代际校验仍是首要一致性条件。 */
    private Duration headTtl = Duration.ofMinutes(10);

    /** 本机短期 L1 缓存配置。 */
    private L1 l1 = new L1();

    /** Redis 访问、回源等待和故障降级配置。 */
    private Redis redis = new Redis();

    /** 实例启动预热与就绪门禁配置。 */
    private Warmup warmup = new Warmup();

    /** 本机短期对象缓存。 */
    @Data
    public static class L1 {

        /** 单实例最多保留的冻结制品数量。 */
        private long maximumSize = 512;

        /** 本机对象最长复用时间。 */
        private Duration expireAfterWrite = Duration.ofSeconds(30);
    }

    /** Redis 共享层访问与降级参数。 */
    @Data
    public static class Redis {

        /** 单次同步等待 Redis 异步命令的超时时间。 */
        private Duration readTimeout = Duration.ofMillis(250);

        /** 等待其他实例完成回源的最长时间。 */
        private Duration lockWait = Duration.ofMillis(500);

        /** single-flight 回源租约，防止持锁实例异常退出后永久阻塞。 */
        private Duration lockLease = Duration.ofSeconds(5);

        /** Redis 故障时是否允许回退权威数据库。 */
        private boolean fallbackEnabled = true;

        /** 降级场景下可接受的本机对象老化窗口，供非在线资格制品使用。 */
        private Duration maxStale = Duration.ofSeconds(30);
    }

    /** 启动预热和 ready 门禁参数。 */
    @Data
    public static class Warmup {

        /** 是否在启动阶段预热当前生效冻结制品。 */
        private boolean enabled = true;

        /** 预热失败时是否阻止实例进入决策流量。 */
        private boolean failOnError = true;

        /** 是否在决策入口强制校验实例 ready 状态。 */
        private boolean readyGateEnabled = true;
    }
}
