package com.folypay.credit.core.event;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RStream;
import org.redisson.api.RedissonClient;
import org.redisson.api.stream.AutoClaimResult;
import org.redisson.api.stream.StreamAddArgs;
import org.redisson.api.stream.StreamCreateGroupArgs;
import org.redisson.api.stream.StreamMessageId;
import org.redisson.api.stream.StreamReadGroupArgs;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * credit 风险决策事件 Redis Stream 消费组消费者：自动认领超时待处理消息、
 * 失败尾部重投、超过最大尝试次数或载荷损坏进入死信流。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "credit.risk.event-stream", name = "enabled", havingValue = "true",
    matchIfMissing = true)
public class RiskDecisionEventStreamConsumer {

    public static final String DEFAULT_STREAM_KEY = "risk:decision:events";
    public static final String DEFAULT_GROUP = "credit-risk-decision";

    private static final String MESSAGE_FIELD = "message";
    private static final int MAX_ERROR_LENGTH = 500;

    private final RedissonClient redissonClient;
    private final CreditRiskEventService eventService;
    private final JsonMapper jsonMapper;
    private final String streamKey;
    private final String groupName;
    private final String dlqKey;
    private final int readCount;
    private final Duration readTimeout;
    private final long claimIdleTimeoutMs;
    private final int claimCount;
    private final int maxAttempts;
    private final int maxLen;
    private final String consumerName = "credit-" + UUID.randomUUID();

    private RStream<String, Object> stream;
    private RStream<String, Object> dlqStream;
    private ExecutorService executor;
    private volatile boolean running;
    private volatile String startupError;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    public RiskDecisionEventStreamConsumer(
        RedissonClient redissonClient,
        CreditRiskEventService eventService,
        JsonMapper jsonMapper,
        @Value("${credit.risk.event-stream.key:" + DEFAULT_STREAM_KEY + "}") String streamKey,
        @Value("${credit.risk.event-stream.group:" + DEFAULT_GROUP + "}") String groupName,
        @Value("${credit.risk.event-stream.dlq-key:" + DEFAULT_STREAM_KEY + ":dlq}") String dlqKey,
        @Value("${credit.risk.event-stream.read-count:10}") int readCount,
        @Value("${credit.risk.event-stream.read-timeout:2s}") Duration readTimeout,
        @Value("${credit.risk.event-stream.claim-idle-timeout:30s}") Duration claimIdleTimeout,
        @Value("${credit.risk.event-stream.claim-count:10}") int claimCount,
        @Value("${credit.risk.event-stream.max-attempts:5}") int maxAttempts,
        @Value("${credit.risk.event-stream.max-len:10000}") int maxLen) {
        this.redissonClient = redissonClient;
        this.eventService = eventService;
        this.jsonMapper = jsonMapper;
        requireText(streamKey, "credit.risk.event-stream.key");
        requireText(groupName, "credit.risk.event-stream.group");
        requireText(dlqKey, "credit.risk.event-stream.dlq-key");
        requirePositive(readCount, "credit.risk.event-stream.read-count");
        if (readTimeout == null || readTimeout.isZero() || readTimeout.isNegative()) {
            throw new IllegalArgumentException("credit.risk.event-stream.read-timeout必须大于0");
        }
        if (claimIdleTimeout == null || claimIdleTimeout.isZero() || claimIdleTimeout.isNegative()) {
            throw new IllegalArgumentException("credit.risk.event-stream.claim-idle-timeout必须大于0");
        }
        requirePositive(claimCount, "credit.risk.event-stream.claim-count");
        requirePositive(maxAttempts, "credit.risk.event-stream.max-attempts");
        requirePositive(maxLen, "credit.risk.event-stream.max-len");
        this.streamKey = streamKey;
        this.groupName = groupName;
        this.dlqKey = dlqKey;
        this.readCount = readCount;
        this.readTimeout = readTimeout;
        this.claimIdleTimeoutMs = claimIdleTimeout.toMillis();
        this.claimCount = claimCount;
        this.maxAttempts = maxAttempts;
        this.maxLen = maxLen;
    }

    private void requireText(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(property + "不能为空");
        }
    }

    private void requirePositive(int value, String property) {
        if (value <= 0) {
            throw new IllegalArgumentException(property + "必须大于0");
        }
    }

    @PostConstruct
    public void start() {
        if (running) {
            return;
        }
        try {
            stream = redissonClient.getStream(streamKey);
            dlqStream = redissonClient.getStream(dlqKey);
            registerMetrics();
            try {
                stream.createGroup(StreamCreateGroupArgs.name(groupName).id(StreamMessageId.NEWEST).makeStream());
            } catch (RuntimeException exception) {
                if (!String.valueOf(exception.getMessage()).contains("BUSYGROUP")) {
                    log.error("credit风险事件消费组创建失败, stream={}, group={}", streamKey, groupName, exception);
                }
            }
        } catch (RuntimeException exception) {
            startupError = errorMessage(exception);
            log.error("credit风险事件流消费者启动失败, stream={}, group={}", streamKey, groupName, exception);
            return;
        }
        running = true;
        executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "credit-risk-event-stream");
            thread.setDaemon(true);
            return thread;
        });
        executor.execute(this::poll);
    }

    @PreDestroy
    public void stop() {
        running = false;
        if (executor != null) {
            executor.shutdownNow();
        }
        try {
            if (stream != null && stream.isExists()) {
                stream.removeConsumer(groupName, consumerName);
            }
        } catch (RuntimeException exception) {
            log.debug("移除credit风险事件消费者失败, group={}", groupName, exception);
        }
    }

    public String getStartupError() {
        return startupError;
    }

    public boolean isHealthy() {
        if (startupError != null || !running || stream == null) {
            return false;
        }
        try {
            return stream.isExists();
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private void poll() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                claimPending();
                Map<StreamMessageId, Map<String, Object>> messages = stream.readGroup(
                    groupName, consumerName, StreamReadGroupArgs.neverDelivered()
                        .count(readCount)
                        .timeout(readTimeout));
                process(messages);
            } catch (RuntimeException exception) {
                if (running) {
                    log.error("credit风险事件流消费异常, stream={}, group={}", streamKey, groupName, exception);
                }
                sleepQuietly();
            }
        }
    }

    private void claimPending() {
        AutoClaimResult<String, Object> claimed = stream.autoClaim(groupName, consumerName,
            claimIdleTimeoutMs, TimeUnit.MILLISECONDS, StreamMessageId.MIN, claimCount);
        process(claimed.getMessages());
    }

    private void process(Map<StreamMessageId, Map<String, Object>> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        for (Map.Entry<StreamMessageId, Map<String, Object>> entry : messages.entrySet()) {
            processEntry(entry.getKey(), entry.getValue());
        }
    }

    private void processEntry(StreamMessageId messageId, Map<String, Object> fields) {
        String body = messageBody(fields);
        RemoteRiskDecisionEvent event;
        try {
            if (StringUtils.isBlank(body)) {
                throw new IllegalArgumentException("事件缺少message字段");
            }
            event = jsonMapper.readValue(body, RemoteRiskDecisionEvent.class);
        } catch (RuntimeException exception) {
            deadLetter(messageId, fields, 1, "风险事件消息解析失败:" + exception.getMessage(), null);
            return;
        }
        try {
            eventService.handle(event);
            stream.ack(groupName, messageId);
            count("success");
        } catch (CreditRiskEventService.PermanentEventException exception) {
            count("dlq");
            deadLetter(messageId, fields, event.getAttempts() + 1, exception.getMessage(), event);
        } catch (RuntimeException exception) {
            int attempts = event.getAttempts() + 1;
            if (attempts >= maxAttempts) {
                count("dlq");
                deadLetter(messageId, fields, attempts, errorMessage(exception), event);
            } else {
                count("retry");
                requeue(messageId, fields, event, attempts, errorMessage(exception));
            }
        }
    }

    private void registerMetrics() {
        if (meterRegistry == null) {
            return;
        }
        try {
            Gauge.builder("credit_risk_event_stream_length", stream,
                value -> streamLength(value)).tag("stream", "events").register(meterRegistry);
            Gauge.builder("credit_risk_event_stream_length", dlqStream,
                value -> streamLength(value)).tag("stream", "dlq").register(meterRegistry);
            Gauge.builder("credit_risk_event_stream_pending", stream,
                value -> pendingCount(value)).tag("stream", "events").tag("group", groupName)
                .register(meterRegistry);
            Gauge.builder("credit_risk_event_stream_lag", stream,
                value -> consumerGroupLag(value)).tag("stream", "events").tag("group", groupName)
                .register(meterRegistry);
            Gauge.builder("credit_risk_event_consumer_pending", stream,
                value -> consumerPendingCount(value)).tag("group", groupName).tag("consumer", consumerName)
                .register(meterRegistry);
        } catch (RuntimeException exception) {
            log.warn("注册credit风险事件流指标失败, stream={}", streamKey, exception);
        }
    }

    private long streamLength(RStream<String, Object> target) {
        try {
            return target == null ? 0L : target.size();
        } catch (RuntimeException exception) {
            return 0L;
        }
    }

    private long pendingCount(RStream<String, Object> target) {
        try {
            return target == null ? 0L : target.getPendingInfo(groupName).getTotal();
        } catch (RuntimeException exception) {
            return 0L;
        }
    }

    private long consumerGroupLag(RStream<String, Object> target) {
        try {
            if (target == null) {
                return 0L;
            }
            return target.listGroups().stream()
                .filter(group -> groupName.equals(group.getName()))
                .findFirst()
                .map(group -> group.getLag() < 0 ? group.getPending() : group.getLag())
                .map(Integer::longValue)
                .orElse(0L);
        } catch (RuntimeException exception) {
            return 0L;
        }
    }

    private long consumerPendingCount(RStream<String, Object> target) {
        try {
            if (target == null) {
                return 0L;
            }
            return target.listConsumers(groupName).stream()
                .filter(consumer -> consumerName.equals(consumer.getName()))
                .findFirst()
                .map(consumer -> (long) consumer.getPending())
                .orElse(0L);
        } catch (RuntimeException exception) {
            return 0L;
        }
    }

    private void count(String result) {
        if (meterRegistry == null) {
            return;
        }
        Counter.builder("credit_risk_event_consume_total")
            .tag("result", result)
            .tag("group", groupName)
            .register(meterRegistry)
            .increment();
    }

    private void requeue(StreamMessageId messageId, Map<String, Object> fields, RemoteRiskDecisionEvent event,
                         int attempts, String error) {
        event.setAttempts(attempts);
        event.setLastError(truncate(error));
        Map<String, Object> retryFields = new LinkedHashMap<>(fields);
        retryFields.put(MESSAGE_FIELD, jsonMapper.writeValueAsString(event));
        retryFields.put("attempts", attempts);
        stream.add(StreamAddArgs.<String, Object>entries(retryFields)
            .trimNonStrict().maxLen(maxLen).noLimit());
        stream.ack(groupName, messageId);
        log.warn("credit风险事件处理失败,准备重试, eventId={}, attempts={}, group={}, error={}",
            event.getEventId(), attempts, groupName, error);
    }

    private void deadLetter(StreamMessageId messageId, Map<String, Object> fields, int attempts, String error,
                            RemoteRiskDecisionEvent event) {
        Map<String, Object> dlqFields = new LinkedHashMap<>(fields);
        if (event != null) {
            event.setAttempts(attempts);
            event.setLastError(truncate(error));
            dlqFields.put(MESSAGE_FIELD, jsonMapper.writeValueAsString(event));
        }
        dlqFields.put("attempts", attempts);
        dlqFields.put("lastError", truncate(error));
        dlqStream.add(StreamAddArgs.<String, Object>entries(dlqFields)
            .trimNonStrict().maxLen(maxLen).noLimit());
        stream.ack(groupName, messageId);
        log.error("credit风险事件进入死信流, eventId={}, dlqKey={}, attempts={}, error={}",
            event == null ? null : event.getEventId(), dlqKey, attempts, error);
    }

    private String messageBody(Map<String, Object> fields) {
        if (fields == null) {
            return null;
        }
        Object raw = fields.get(MESSAGE_FIELD);
        return raw == null ? null : raw.toString();
    }

    private String errorMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return StringUtils.isBlank(message) ? exception.getClass().getSimpleName() : message;
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > MAX_ERROR_LENGTH ? value.substring(0, MAX_ERROR_LENGTH) : value;
    }

    private void sleepQuietly() {
        try {
            Thread.sleep(500L);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
