package com.folypay.risk.core.cache;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.folypay.risk.config.properties.RiskDecisionCacheProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBucket;
import org.redisson.api.RFuture;
import org.redisson.api.RLock;
import org.redisson.api.RTopic;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * 决策冻结制品共享缓存：Redis 保存跨实例共享的不可变制品，本机仅保留有界短期对象缓存。
 *
 * <p>客户变量值、最终决策、审批与幂等结果不经过本缓存。可变状态写入通过全局代际和失效事件
 * 使其他实例的 L1 立即淘汰；Redis 异常时除可证明不可变的策略内容外均回退权威数据库。</p>
 */
@Component
public class RiskDecisionArtifactCache {

    private static final String EPOCH_SCOPE = "global";

    /** 冻结决策制品类别，类别编码同时进入缓存键和值信封。 */
    public enum Kind {
        STRATEGY("strategy"),
        VARIABLE_PLAN("variable-plan"),
        MODEL("model"),
        ROUTE("route");

        private final String code;

        Kind(String code) {
            this.code = code;
        }

        /** 返回进入 Redis 键、信封和指标标签的稳定类别编码。 */
        public String code() {
            return code;
        }
    }

    /** 回源得到的冻结制品哈希与可序列化负载。 */
    public record BuiltArtifact<T>(String artifactHash, T payload) {
    }

    /** 调用方对反序列化负载执行领域哈希和门禁校验。 */
    @FunctionalInterface
    public interface ArtifactValidator<T> {

        /** 校验失败时抛出 ServiceException，使损坏缓存被丢弃并触发权威重建。 */
        void validate(T payload, String artifactHash);
    }

    private final RedissonClient client;
    private final JsonMapper jsonMapper;
    private final MeterRegistry meterRegistry;
    private final RiskDecisionCacheProperties properties;
    private final Cache<L1Key, L1Value> localCache;
    private volatile long lastObservedEpoch;
    private volatile int listenerId = -1;

    /** Spring 注入可选的 Redis、JSON 和指标基础设施。 */
    @Autowired
    public RiskDecisionArtifactCache(ObjectProvider<RedissonClient> clientProvider,
                                     ObjectProvider<JsonMapper> jsonMapperProvider,
                                     ObjectProvider<MeterRegistry> meterRegistryProvider,
                                     RiskDecisionCacheProperties properties) {
        this(clientProvider.getIfAvailable(), jsonMapperProvider.getIfAvailable(),
            meterRegistryProvider.getIfAvailable(), properties);
    }

    /** 显式构造共享缓存组件，便于单元测试验证故障与并发语义。 */
    public RiskDecisionArtifactCache(RedissonClient client, JsonMapper jsonMapper, MeterRegistry meterRegistry,
                                     RiskDecisionCacheProperties properties) {
        this.client = client;
        this.jsonMapper = jsonMapper;
        this.meterRegistry = meterRegistry;
        this.properties = properties == null ? new RiskDecisionCacheProperties() : properties;
        this.localCache = Caffeine.newBuilder()
            .maximumSize(Math.max(1L, this.properties.getL1().getMaximumSize()))
            .expireAfterWrite(positive(this.properties.getL1().getExpireAfterWrite(), Duration.ofSeconds(30)))
            .recordStats()
            .build();
    }

    @PostConstruct
    void subscribeInvalidation() {
        registerL1Gauge();
        if (!properties.isEnabled() || client == null) {
            return;
        }
        try {
            RTopic topic = client.getTopic(topicKey());
            listenerId = topic.addListener(String.class, (channel, message) -> invalidateLocal("remote-event"));
        } catch (RuntimeException exception) {
            recordOperation("subscribe", "failed");
        }
    }

    @PreDestroy
    void unsubscribeInvalidation() {
        if (client == null || listenerId < 0) {
            return;
        }
        try {
            client.getTopic(topicKey()).removeListener(listenerId);
        } catch (RuntimeException ignored) {
            // 应用关闭期间远程监听器会随连接释放
        }
    }

    /**
     * 优先读取本机与 Redis 冻结制品；缺失时通过跨实例 single-flight 仅回源一次。
     *
     * @param kind        冻结制品类别
     * @param objectId    稳定业务对象标识，例如 versionId 或 setId:version
     * @param payloadType 负载类型
     * @param validator   领域哈希和门禁校验
     * @param loader      权威数据库回源与编译构造器
     * @param <T>         可序列化冻结制品类型
     * @return 经校验的冻结制品
     */
    public <T> T getOrLoad(Kind kind, String objectId, Class<T> payloadType, ArtifactValidator<T> validator,
                           Supplier<BuiltArtifact<T>> loader) {
        requireIdentity(kind, objectId);
        if (!properties.isEnabled() || client == null) {
            recordRequest(kind, "disabled");
            return validateBuilt(loader.get(), validator);
        }
        final long epoch;
        try {
            epoch = currentEpoch();
            lastObservedEpoch = epoch;
            T local = localHit(kind, objectId, epoch, payloadType);
            if (local != null) {
                recordRequest(kind, "l1_hit");
                return local;
            }
            T remote = readRemote(kind, objectId, epoch, payloadType, validator);
            if (remote != null) {
                recordRequest(kind, "l2_hit");
                return remote;
            }
            return loadSingleFlight(kind, objectId, epoch, payloadType, validator, loader);
        } catch (CacheUnavailableException exception) {
            recordRequest(kind, "degrade");
            recordOperation("request", "redis_unavailable");
            if (!properties.getRedis().isFallbackEnabled()) {
                throw new ServiceException("共享决策缓存不可用且未启用权威数据库降级: " + kind.code(), exception);
            }
            T local = kind == Kind.STRATEGY ? staleLocal(kind, objectId, payloadType) : null;
            return local != null ? local : validateBuilt(loader.get(), validator);
        }
    }

    /**
     * 推进全局缓存代际并通知所有实例淘汰 L1。生命周期写路径在事务提交前调用，失败会阻止幂等状态错误提交。
     *
     * @param reason 触发失效的业务动作
     * @return 推进后的代际号
     */
    public long advanceEpoch(String reason) {
        if (!properties.isEnabled() || client == null) {
            return 0L;
        }
        long next = incrementEpoch(reason);
        if (TransactionSynchronizationManager.isActualTransactionActive()
            && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        // 提交后再推进一次，淘汰提交窗口内可能按新代际写入的旧数据库快照。
                        incrementEpoch(reason + ":committed");
                    } catch (RuntimeException exception) {
                        recordOperation("epoch_post_commit", "failed");
                    }
                }
            });
        }
        return next;
    }

    private long incrementEpoch(String reason) {
        long started = System.nanoTime();
        try {
            RAtomicLong epoch = client.getAtomicLong(epochKey());
            long next = await(epoch.incrementAndGetAsync());
            lastObservedEpoch = next;
            invalidateLocal("local-write");
            RTopic topic = client.getTopic(topicKey());
            await(topic.publishAsync(next + "|" + (reason == null ? "unspecified" : reason)));
            recordOperation("epoch", "success", started);
            return next;
        } catch (RuntimeException exception) {
            recordOperation("epoch", "failed", started);
            throw new ServiceException("决策缓存代际推进失败，生命周期变更已阻止提交", exception);
        }
    }

    /** 立即清空当前实例 L1；用于远程失效事件和管理操作后的本地兜底。 */
    public void invalidateLocal(String reason) {
        localCache.invalidateAll();
        recordOperation("invalidate", reason == null ? "unspecified" : reason);
    }

    /** 当前本机 L1 近似条目数，用于运维指标。 */
    public long localSize() {
        localCache.cleanUp();
        return localCache.estimatedSize();
    }

    private <T> T loadSingleFlight(Kind kind, String objectId, long epoch, Class<T> payloadType,
                                   ArtifactValidator<T> validator, Supplier<BuiltArtifact<T>> loader) {
        RLock lock = client.getLock(lockKey(kind, objectId));
        boolean acquired = false;
        long started = System.nanoTime();
        try {
            long waitMillis = Math.max(1L, properties.getRedis().getLockWait().toMillis());
            long leaseMillis = Math.max(waitMillis, properties.getRedis().getLockLease().toMillis());
            acquired = Boolean.TRUE.equals(await(lock.tryLockAsync(waitMillis, leaseMillis, TimeUnit.MILLISECONDS),
                waitMillis + timeoutMillis()));
        } catch (CacheUnavailableException exception) {
            recordOperation("lock", "failed", started);
            return validateBuilt(loader.get(), validator);
        }
        if (!acquired) {
            recordRequest(kind, "wait_timeout");
            recordOperation("lock", "wait_timeout", started);
            return validateBuilt(loader.get(), validator);
        }
        try {
            T retry = readRemote(kind, objectId, epoch, payloadType, validator);
            if (retry != null) {
                recordRequest(kind, "wait_hit");
                return retry;
            }
            long loadStarted = System.nanoTime();
            BuiltArtifact<T> built = loader.get();
            validateBuilt(built, validator);
            recordLoad(kind, "database", loadStarted);
            try {
                writeRemote(kind, objectId, epoch, built);
                L1Value local = new L1Value(built.artifactHash(), built.payload(), System.nanoTime());
                localCache.put(new L1Key(epoch, kind, objectId), local);
            } catch (CacheUnavailableException exception) {
                recordOperation("write", "failed");
            } catch (RuntimeException exception) {
                recordOperation("write", "serialization_failed");
            }
            recordRequest(kind, "miss_load");
            return built.payload();
        } finally {
            try {
                if (lock.isHeldByCurrentThread()) {
                    await(lock.unlockAsync());
                }
            } catch (RuntimeException ignored) {
                recordOperation("unlock", "failed");
            }
        }
    }

    private <T> T readRemote(Kind kind, String objectId, long epoch, Class<T> payloadType,
                             ArtifactValidator<T> validator) {
        String headKey = headKey(kind, objectId);
        String headJson = get(headKey);
        if (headJson == null) {
            return null;
        }
        RiskDecisionCacheHead head;
        try {
            head = jsonMapper.readValue(headJson, RiskDecisionCacheHead.class);
        } catch (RuntimeException exception) {
            discard(headKey, "head_json");
            return null;
        }
        if (head == null || head.artifactHash() == null) {
            discard(headKey, "head_empty");
            return null;
        }
        if (!head.isValid(properties.getSchemaVersion(), kind.code(), objectId, head.epoch())) {
            discard(headKey, "head_hash");
            return null;
        }
        if (head.epoch() != epoch) {
            return null;
        }
        String artifactKey = artifactKey(kind, objectId, head.artifactHash());
        String envelopeJson = get(artifactKey);
        if (envelopeJson == null) {
            discard(headKey, "artifact_missing");
            return null;
        }
        try {
            RiskDecisionCacheEnvelope envelope = jsonMapper.readValue(envelopeJson, RiskDecisionCacheEnvelope.class);
            if (!envelope.isValid(properties.getSchemaVersion(), kind.code(), objectId, head.artifactHash())) {
                discard(artifactKey, "envelope_hash");
                discard(headKey, "envelope_hash");
                return null;
            }
            T payload = jsonMapper.readValue(envelope.payload(), payloadType);
            validator.validate(payload, head.artifactHash());
            localCache.put(new L1Key(epoch, kind, objectId),
                new L1Value(head.artifactHash(), payload, System.nanoTime()));
            return payload;
        } catch (ServiceException exception) {
            discard(artifactKey, "artifact_hash");
            discard(headKey, "artifact_hash");
            return null;
        } catch (RuntimeException exception) {
            discard(artifactKey, "payload_json");
            discard(headKey, "payload_json");
            return null;
        }
    }

    private <T> void writeRemote(Kind kind, String objectId, long epoch, BuiltArtifact<T> built) {
        String payloadJson = jsonMapper.writeValueAsString(built.payload());
        RiskDecisionCacheEnvelope envelope = RiskDecisionCacheEnvelope.create(properties.getSchemaVersion(),
            kind.code(), objectId, built.artifactHash(), Instant.now().toString(), payloadJson);
        String envelopeJson = jsonMapper.writeValueAsString(envelope);
        set(artifactKey(kind, objectId, built.artifactHash()), envelopeJson, properties.getArtifactTtl());
        RiskDecisionCacheHead head = RiskDecisionCacheHead.create(properties.getSchemaVersion(), kind.code(), objectId,
            built.artifactHash(), epoch, Instant.now().toString());
        set(headKey(kind, objectId), jsonMapper.writeValueAsString(head), properties.getHeadTtl());
    }

    private <T> T localHit(Kind kind, String objectId, long epoch, Class<T> payloadType) {
        L1Value value = localCache.getIfPresent(new L1Key(epoch, kind, objectId));
        if (value == null || !payloadType.isInstance(value.payload())) {
            return null;
        }
        return payloadType.cast(value.payload());
    }

    private <T> T staleLocal(Kind kind, String objectId, Class<T> payloadType) {
        L1Value value = localCache.getIfPresent(new L1Key(lastObservedEpoch, kind, objectId));
        if (value == null || !payloadType.isInstance(value.payload())) {
            return null;
        }
        Duration age = Duration.ofNanos(Math.max(0L, System.nanoTime() - value.loadedAtNanos()));
        if (age.compareTo(properties.getRedis().getMaxStale()) > 0) {
            localCache.invalidate(new L1Key(lastObservedEpoch, kind, objectId));
            return null;
        }
        recordOperation("fallback", "l1_stale_within_budget");
        return payloadType.cast(value.payload());
    }

    private <T> T validateBuilt(BuiltArtifact<T> built, ArtifactValidator<T> validator) {
        if (built == null || built.payload() == null || built.artifactHash() == null
            || built.artifactHash().isBlank()) {
            throw new ServiceException("决策缓存回源未返回完整冻结制品");
        }
        validator.validate(built.payload(), built.artifactHash());
        return built.payload();
    }

    private long currentEpoch() {
        long started = System.nanoTime();
        try {
            RAtomicLong atomicLong = client.getAtomicLong(epochKey());
            long value = await(atomicLong.getAsync());
            recordOperation("epoch_read", "success", started);
            return value;
        } catch (RuntimeException exception) {
            recordOperation("epoch_read", "failed", started);
            throw exception instanceof CacheUnavailableException unavailable ? unavailable
                : new CacheUnavailableException("读取决策缓存代际失败", exception);
        }
    }

    private String get(String key) {
        long started = System.nanoTime();
        try {
            RBucket<String> bucket = client.getBucket(key);
            String value = await(bucket.getAsync());
            recordOperation("get", "success", started);
            return value;
        } catch (RuntimeException exception) {
            recordOperation("get", "failed", started);
            throw exception instanceof CacheUnavailableException unavailable ? unavailable
                : new CacheUnavailableException("读取 Redis 决策制品失败: " + key, exception);
        }
    }

    private void set(String key, String value, Duration ttl) {
        long started = System.nanoTime();
        try {
            RBucket<String> bucket = client.getBucket(key);
            await(bucket.setAsync(value, positive(ttl, Duration.ofHours(1))));
            recordOperation("set", "success", started);
        } catch (RuntimeException exception) {
            recordOperation("set", "failed", started);
            throw exception instanceof CacheUnavailableException unavailable ? unavailable
                : new CacheUnavailableException("写入 Redis 决策制品失败: " + key, exception);
        }
    }

    private void discard(String key, String reason) {
        try {
            RBucket<String> bucket = client.getBucket(key);
            await(bucket.deleteAsync());
            recordOperation("discard", reason);
        } catch (RuntimeException exception) {
            recordOperation("discard", "failed");
        }
    }

    private <T> T await(RFuture<T> future) {
        return await(future, timeoutMillis());
    }

    private <T> T await(RFuture<T> future, long timeoutMillis) {
        if (future == null) {
            throw new CacheUnavailableException("Redis 异步结果不存在", null);
        }
        try {
            return future.get(Math.max(1L, timeoutMillis), TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new CacheUnavailableException("等待 Redis 决策缓存被中断", exception);
        } catch (TimeoutException exception) {
            future.cancel(true);
            throw new CacheUnavailableException("等待 Redis 决策缓存超时", exception);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause() == null ? exception : exception.getCause();
            throw new CacheUnavailableException("Redis 决策缓存命令失败", cause);
        } catch (RuntimeException exception) {
            throw new CacheUnavailableException("Redis 决策缓存命令异常", exception);
        }
    }

    private void registerL1Gauge() {
        if (meterRegistry == null) {
            return;
        }
        Gauge.builder("risk.decision.cache.l1.size", this, RiskDecisionArtifactCache::localSize)
            .description("本机决策冻结制品 L1 近似条目数")
            .register(meterRegistry);
    }

    private void recordRequest(Kind kind, String result) {
        if (meterRegistry == null) {
            return;
        }
        Counter.builder("risk.decision.cache.requests")
            .description("风险决策冻结制品缓存请求")
            .tags("kind", kind.code(), "result", result)
            .register(meterRegistry).increment();
    }

    private void recordOperation(String operation, String result) {
        recordOperation(operation, result, 0L);
    }

    private void recordOperation(String operation, String result, long startedNanos) {
        if (meterRegistry == null) {
            return;
        }
        if (startedNanos > 0L) {
            Timer.builder("risk.decision.cache.redis")
                .tags("operation", operation, "result", result)
                .register(meterRegistry)
                .record(System.nanoTime() - startedNanos, TimeUnit.NANOSECONDS);
        }
        Counter.builder("risk.decision.cache.operations")
            .tags("operation", operation, "result", result)
            .register(meterRegistry).increment();
    }

    private void recordLoad(Kind kind, String source, long startedNanos) {
        if (meterRegistry == null) {
            return;
        }
        Timer.builder("risk.decision.cache.load")
            .description("决策冻结制品权威回源与构造耗时")
            .tags("kind", kind.code(), "source", source)
            .register(meterRegistry)
            .record(System.nanoTime() - startedNanos, TimeUnit.NANOSECONDS);
    }

    private String artifactKey(Kind kind, String objectId, String artifactHash) {
        return properties.getKeyPrefix() + ":" + kind.code() + ":" + keyObjectId(objectId) + ":" + artifactHash;
    }

    private String headKey(Kind kind, String objectId) {
        return properties.getKeyPrefix() + ":head:" + kind.code() + ":" + keyObjectId(objectId);
    }

    private String lockKey(Kind kind, String objectId) {
        return properties.getKeyPrefix() + ":lock:" + kind.code() + ":" + EncryptUtils.encryptBySha256(objectId);
    }

    private String epochKey() {
        return properties.getKeyPrefix() + ":epoch:" + EPOCH_SCOPE;
    }

    private String topicKey() {
        return properties.getKeyPrefix() + ":invalidate";
    }

    private static String keyObjectId(String objectId) {
        return objectId.length() <= 160 && objectId.matches("[A-Za-z0-9._:-]+")
            ? objectId : EncryptUtils.encryptBySha256(objectId);
    }

    private static void requireIdentity(Kind kind, String objectId) {
        if (kind == null || objectId == null || objectId.isBlank()) {
            throw new IllegalArgumentException("决策缓存类别和冻结对象标识不能为空");
        }
    }

    private long timeoutMillis() {
        return Math.max(1L, properties.getRedis().getReadTimeout().toMillis());
    }

    private static Duration positive(Duration value, Duration fallback) {
        return value == null || value.isZero() || value.isNegative() ? fallback : value;
    }

    private record L1Key(long epoch, Kind kind, String objectId) {
    }

    private record L1Value(String artifactHash, Object payload, long loadedAtNanos) {
    }

    private static final class CacheUnavailableException extends RuntimeException {

        private CacheUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
