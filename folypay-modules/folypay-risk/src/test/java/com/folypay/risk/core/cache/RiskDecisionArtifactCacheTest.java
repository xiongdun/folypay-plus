package com.folypay.risk.core.cache;

import com.folypay.risk.config.properties.RiskDecisionCacheProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBucket;
import org.redisson.api.RFuture;
import org.redisson.api.RLock;
import org.redisson.api.RTopic;
import org.redisson.api.RedissonClient;
import org.redisson.api.listener.MessageListener;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Redis 共享冻结制品缓存的多实例、single-flight、失效传播、篡改和故障测试。
 */
class RiskDecisionArtifactCacheTest {

    private static final String PREFIX = "risk:decision:v1";
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void newInstanceReusesRedisArtifactAndRebuildsTamperedEnvelope() {
        InMemoryRedis redis = new InMemoryRedis();
        RiskDecisionArtifactCache first = cache(redis);
        RiskDecisionArtifactCache second = cache(redis);
        AtomicInteger loads = new AtomicInteger();

        TestPayload loaded = first.getOrLoad(RiskDecisionArtifactCache.Kind.STRATEGY, "42", TestPayload.class,
            validator(), () -> built(loads.getAndIncrement() == 0 ? "one" : "rebuilt"));
        TestPayload reused = second.getOrLoad(RiskDecisionArtifactCache.Kind.STRATEGY, "42", TestPayload.class,
            validator(), () -> built("数据库不应被再次访问"));

        assertEquals("one", loaded.value());
        assertEquals("one", reused.value());
        assertEquals(1, loads.get());

        String artifactKey = PREFIX + ":strategy:42:" + "a".repeat(64);
        String envelope = redis.buckets.get(artifactKey);
        assertNotNull(envelope);
        redis.buckets.put(artifactKey,
            envelope.replace("{\\\"value\\\":\\\"one\\\"}", "{\\\"value\\\":\\\"tampered\\\"}"));

        RiskDecisionArtifactCache third = cache(redis);
        TestPayload repaired = third.getOrLoad(RiskDecisionArtifactCache.Kind.STRATEGY, "42", TestPayload.class,
            validator(), () -> {
                loads.incrementAndGet();
                return built("rebuilt");
            });

        assertEquals("rebuilt", repaired.value());
        assertEquals(2, loads.get());
        assertEquals("rebuilt", cache(redis).getOrLoad(RiskDecisionArtifactCache.Kind.STRATEGY, "42",
            TestPayload.class, validator(), () -> built("不应再次回源")).value());
        assertEquals(2, loads.get());
    }

    @Test
    void concurrentMissAcrossInstancesBuildsOnlyOnce() throws Exception {
        InMemoryRedis redis = new InMemoryRedis();
        redis.lockWait = Duration.ofSeconds(2);
        RiskDecisionArtifactCache first = cache(redis);
        RiskDecisionArtifactCache second = cache(redis);
        AtomicInteger loads = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<TestPayload> left = executor.submit(() -> {
                start.await();
                return first.getOrLoad(RiskDecisionArtifactCache.Kind.VARIABLE_PLAN, "9:V1",
                    TestPayload.class, validator(), () -> slowBuilt(loads, "shared"));
            });
            Future<TestPayload> right = executor.submit(() -> {
                start.await();
                return second.getOrLoad(RiskDecisionArtifactCache.Kind.VARIABLE_PLAN, "9:V1",
                    TestPayload.class, validator(), () -> slowBuilt(loads, "shared"));
            });
            start.countDown();
            assertEquals("shared", left.get(5, TimeUnit.SECONDS).value());
            assertEquals("shared", right.get(5, TimeUnit.SECONDS).value());
            assertEquals(1, loads.get(), "两个实例并发未命中必须只回源一次");
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void epochAdvanceAndTopicEventInvalidateAllInstanceL1() {
        InMemoryRedis redis = new InMemoryRedis();
        RiskDecisionArtifactCache first = cache(redis);
        RiskDecisionArtifactCache second = cache(redis);
        first.subscribeInvalidation();
        second.subscribeInvalidation();
        AtomicInteger loads = new AtomicInteger();
        first.getOrLoad(RiskDecisionArtifactCache.Kind.MODEL, "8", TestPayload.class, validator(),
            () -> built(loads, "approved"));
        second.getOrLoad(RiskDecisionArtifactCache.Kind.MODEL, "8", TestPayload.class, validator(),
            () -> built(loads, "unexpected"));
        assertEquals(1, loads.get());
        assertEquals(1L, first.localSize());
        assertEquals(1L, second.localSize());

        assertEquals(1L, second.advanceEpoch("model-retired:8"));

        assertEquals(0L, first.localSize());
        assertEquals(0L, second.localSize());
        TestPayload reloaded = first.getOrLoad(RiskDecisionArtifactCache.Kind.MODEL, "8", TestPayload.class,
            validator(), () -> built(loads, "reloaded"));
        assertEquals("reloaded", reloaded.value());
        assertEquals(2, loads.get(), "代际变化后的旧头指针不可继续命中");
    }

    @Test
    void redisOutageFallsBackToAuthorityAndRecordsDegradeMetric() {
        InMemoryRedis redis = new InMemoryRedis();
        redis.unavailable = true;
        SimpleMeterRegistry metrics = new SimpleMeterRegistry();
        RiskDecisionCacheProperties properties = properties();
        RiskDecisionArtifactCache cache = new RiskDecisionArtifactCache(redis.client(), jsonMapper, metrics, properties);
        AtomicInteger loads = new AtomicInteger();

        TestPayload payload = cache.getOrLoad(RiskDecisionArtifactCache.Kind.MODEL, "7", TestPayload.class,
            validator(), () -> built(loads, "authority"));

        assertEquals("authority", payload.value());
        assertEquals(1, loads.get());
        assertEquals(1.0, metrics.get("risk.decision.cache.requests")
            .tag("kind", "model").tag("result", "degrade").counter().count());
        assertTrue(redis.buckets.isEmpty(), "Redis故障时不得伪写共享缓存");
    }

    @Test
    void authorityRebuildThatFailsGateIsNeverReturned() {
        InMemoryRedis redis = new InMemoryRedis();
        RiskDecisionArtifactCache cache = cache(redis);
        assertThrows(IllegalStateException.class, () -> cache.getOrLoad(
            RiskDecisionArtifactCache.Kind.MODEL, "6", TestPayload.class,
            (payload, hash) -> {
                throw new IllegalStateException("模型已退役");
            },
            () -> built("rejected")));
    }

    private RiskDecisionArtifactCache cache(InMemoryRedis redis) {
        return new RiskDecisionArtifactCache(redis.client(), jsonMapper, new SimpleMeterRegistry(), properties());
    }

    private RiskDecisionCacheProperties properties() {
        RiskDecisionCacheProperties properties = new RiskDecisionCacheProperties();
        properties.getRedis().setReadTimeout(Duration.ofMillis(500));
        properties.getRedis().setLockWait(Duration.ofMillis(300));
        properties.getRedis().setLockLease(Duration.ofSeconds(2));
        properties.getL1().setExpireAfterWrite(Duration.ofSeconds(30));
        return properties;
    }

    private RiskDecisionArtifactCache.ArtifactValidator<TestPayload> validator() {
        return (payload, hash) -> {
            if (payload == null || List.of("tampered", "rejected", "duplicate").contains(payload.value())) {
                throw new IllegalStateException("负载校验失败");
            }
        };
    }

    private RiskDecisionArtifactCache.BuiltArtifact<TestPayload> built(String value) {
        return new RiskDecisionArtifactCache.BuiltArtifact<>("a".repeat(64), new TestPayload(value));
    }

    private RiskDecisionArtifactCache.BuiltArtifact<TestPayload> built(AtomicInteger loads, String value) {
        loads.incrementAndGet();
        return built(value);
    }

    private RiskDecisionArtifactCache.BuiltArtifact<TestPayload> slowBuilt(AtomicInteger loads, String value) {
        int call = loads.incrementAndGet();
        try {
            Thread.sleep(150);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        return built(call == 1 ? value : "duplicate");
    }

    record TestPayload(String value) {
    }

    /** 仅模拟缓存组件实际使用的 Redisson 命令，用于验证多实例共享语义。 */
    static final class InMemoryRedis {

        private final Map<String, String> buckets = new ConcurrentHashMap<>();
        private final AtomicLong epoch = new AtomicLong();
        private final Map<String, ReentrantLock> locks = new ConcurrentHashMap<>();
        private final List<MessageListener<String>> listeners = new CopyOnWriteArrayList<>();
        private final RedissonClient client = mock(RedissonClient.class);
        private volatile boolean unavailable;
        private volatile Duration lockWait = Duration.ofMillis(300);

        InMemoryRedis() {
            when(client.getBucket(anyString())).thenAnswer(invocation -> bucket(invocation.getArgument(0)));
            RAtomicLong atomic = mock(RAtomicLong.class);
            when(atomic.getAsync()).thenAnswer(invocation -> future(epoch.get(), unavailable));
            when(atomic.incrementAndGetAsync()).thenAnswer(invocation -> future(epoch.incrementAndGet(), unavailable));
            when(client.getAtomicLong(anyString())).thenReturn(atomic);
            when(client.getLock(anyString())).thenAnswer(invocation -> lock(invocation.getArgument(0)));
            RTopic topic = mock(RTopic.class);
            try {
                doAnswer(invocation -> {
                    listeners.add(invocation.getArgument(1));
                    return listeners.size();
                }).when(topic).addListener(eq(String.class), any(MessageListener.class));
                when(topic.publishAsync(any())).thenAnswer(invocation -> {
                    if (unavailable) {
                        return future(null, true);
                    }
                    Object raw = invocation.getRawArguments()[0];
                    String message = String.valueOf(raw);
                    listeners.forEach(listener -> listener.onMessage(PREFIX + ":invalidate", message));
                    return future((long) listeners.size(), false);
                });
            } catch (RuntimeException exception) {
                throw exception;
            }
            when(client.getTopic(anyString())).thenReturn(topic);
        }

        RedissonClient client() {
            return client;
        }

        private RBucket<String> bucket(String key) {
            RBucket<String> bucket = mock(RBucket.class);
            when(bucket.getAsync()).thenAnswer(invocation -> future(buckets.get(key), unavailable));
            doAnswer(invocation -> {
                if (!unavailable) {
                    buckets.put(key, invocation.getArgument(0));
                }
                return future(null, unavailable);
            }).when(bucket).setAsync(anyString(), any(Duration.class));
            when(bucket.deleteAsync()).thenAnswer(invocation -> {
                buckets.remove(key);
                return future(Boolean.TRUE, unavailable);
            });
            return bucket;
        }

        private RLock lock(String key) {
            ReentrantLock delegate = locks.computeIfAbsent(key, ignored -> new ReentrantLock());
            RLock lock = mock(RLock.class);
            when(lock.tryLockAsync(anyLong(), anyLong(), any(TimeUnit.class))).thenAnswer(invocation -> {
                long wait = invocation.getArgument(0);
                TimeUnit unit = invocation.getArgument(2);
                try {
                    return future(delegate.tryLock(wait, unit), unavailable);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return future(false, false);
                }
            });
            when(lock.isHeldByCurrentThread()).thenAnswer(invocation -> delegate.isHeldByCurrentThread());
            when(lock.unlockAsync()).thenAnswer(invocation -> {
                if (delegate.isHeldByCurrentThread()) {
                    delegate.unlock();
                }
                return future(null, false);
            });
            return lock;
        }

        @SuppressWarnings("unchecked")
        private static <T> RFuture<T> future(T value, boolean failure) {
            RFuture<T> future = mock(RFuture.class);
            try {
                when(future.get(anyLong(), any(TimeUnit.class))).thenAnswer(invocation -> {
                    if (failure) {
                        throw new ExecutionException(new IllegalStateException("redis unavailable"));
                    }
                    return value;
                });
            } catch (Exception exception) {
                throw new IllegalStateException(exception);
            }
            return future;
        }
    }
}
