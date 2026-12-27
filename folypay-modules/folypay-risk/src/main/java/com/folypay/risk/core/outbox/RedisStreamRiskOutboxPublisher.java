package com.folypay.risk.core.outbox;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionEvent;
import com.folypay.risk.domain.RiskOutboxEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.redisson.api.RStream;
import org.redisson.api.RedissonClient;
import org.redisson.api.stream.StreamAddArgs;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 基于 Redis Stream 的风险 Outbox 投递实现；写入失败显式抛出交由 Outbox 退避重试或死信。
 */
@Component
@ConditionalOnProperty(prefix = "risk.outbox", name = "channel", havingValue = "redis-stream", matchIfMissing = true)
public class RedisStreamRiskOutboxPublisher implements RiskOutboxPublisher {

    public static final String DEFAULT_STREAM_KEY = "risk:decision:events";

    private final RedissonClient redissonClient;
    private final JsonMapper jsonMapper;
    private final String streamKey;
    private final int maxLen;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    public RedisStreamRiskOutboxPublisher(RedissonClient redissonClient, JsonMapper jsonMapper,
                                          @Value("${risk.event-stream.key:" + DEFAULT_STREAM_KEY + "}") String streamKey,
                                          @Value("${risk.event-stream.max-len:10000}") int maxLen) {
        this.redissonClient = redissonClient;
        this.jsonMapper = jsonMapper;
        if (streamKey == null || streamKey.isBlank()) {
            throw new IllegalArgumentException("risk.event-stream.key不能为空");
        }
        if (maxLen <= 0) {
            throw new IllegalArgumentException("risk.event-stream.max-len必须大于0");
        }
        this.streamKey = streamKey;
        this.maxLen = maxLen;
    }

    @Override
    public void publish(RiskOutboxEvent event) {
        if (event == null || event.getEventId() == null || event.getEventId().isBlank()) {
            throw new ServiceException("风险Outbox事件编号不能为空");
        }
        try {
            RemoteRiskDecisionEvent message = toEvent(event);
            String body = jsonMapper.writeValueAsString(message);
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("eventId", message.getEventId());
            fields.put("eventType", message.getEventType() == null ? "" : message.getEventType());
            fields.put("sceneCode", message.getSceneCode() == null ? "" : message.getSceneCode());
            fields.put("requestId", message.getRequestId() == null ? "" : message.getRequestId());
            fields.put("payloadHash", message.getPayloadHash() == null ? "" : message.getPayloadHash());
            fields.put("message", body);
            RStream<String, Object> stream = redissonClient.getStream(streamKey);
            stream.add(StreamAddArgs.<String, Object>entries(fields)
                .trimNonStrict().maxLen(maxLen).noLimit());
            count("success", event.getEventType());
        } catch (RuntimeException exception) {
            count("failure", event.getEventType());
            throw new ServiceException("风险Outbox写入Redis Stream失败: eventId=" + event.getEventId(), exception);
        }
    }

    private void count(String result, String eventType) {
        if (meterRegistry == null) {
            return;
        }
        Counter counter = Counter.builder("risk_outbox_publish_total")
            .tag("result", result)
            .tag("event_type", eventType == null ? "UNKNOWN" : eventType)
            .register(meterRegistry);
        counter.increment();
    }

    private RemoteRiskDecisionEvent toEvent(RiskOutboxEvent event) {
        RemoteRiskDecisionEvent message = new RemoteRiskDecisionEvent();
        message.setEventId(event.getEventId());
        message.setEventType(event.getEventType());
        message.setAggregateType(event.getAggregateType());
        message.setAggregateId(event.getAggregateId());
        message.setSceneCode(event.getSceneCode());
        message.setRequestId(event.getRequestId());
        message.setDecisionId(parseLong(event.getAggregateId()));
        message.setAttemptNo(attemptNo(event.getHeadersJson()));
        message.setSchemaVersion(event.getSchemaVersion());
        message.setPayloadData(event.getPayloadData());
        message.setPayloadHash(event.getPayloadHash());
        message.setHeadersJson(event.getHeadersJson());
        message.setTraceId(event.getTraceId());
        message.setOccurredAt(event.getCreateTime() != null ? event.getCreateTime() : LocalDateTime.now());
        return message;
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private Integer attemptNo(String headersJson) {
        if (headersJson == null || headersJson.isBlank()) {
            return null;
        }
        try {
            Map<String, Object> headers = jsonMapper.readValue(headersJson, new TypeReference<>() {
            });
            Object value = headers.get("attemptNo");
            return value instanceof Number number ? number.intValue()
                : value == null ? null : Integer.valueOf(value.toString());
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
