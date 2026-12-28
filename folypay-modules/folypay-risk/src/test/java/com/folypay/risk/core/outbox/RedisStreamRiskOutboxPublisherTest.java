package com.folypay.risk.core.outbox;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskOutboxEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.redisson.api.RStream;
import org.redisson.api.RedissonClient;
import org.redisson.api.stream.StreamAddArgs;
import org.redisson.api.stream.StreamMessageId;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisStreamRiskOutboxPublisherTest {

    @Test
    @SuppressWarnings("unchecked")
    void publishesOutboxEventToConfiguredStream() {
        RedissonClient client = mock(RedissonClient.class);
        RStream<String, Object> stream = mock(RStream.class);
        org.mockito.Mockito.doReturn(stream).when(client).getStream("risk:decision:events");
        when(stream.add(any(StreamAddArgs.class))).thenReturn(new StreamMessageId(1L, 1L));
        RedisStreamRiskOutboxPublisher publisher = new RedisStreamRiskOutboxPublisher(client,
            new JsonMapper(), "risk:decision:events", 100);

        publisher.publish(outboxEvent());

        ArgumentCaptor<StreamAddArgs<String, Object>> captor = ArgumentCaptor.forClass(StreamAddArgs.class);
        verify(stream).add(captor.capture());
        assertTrue(captor.getValue() != null);
    }

    @Test
    @SuppressWarnings("unchecked")
    void propagatesRedisFailureToOutboxRetry() {
        RedissonClient client = mock(RedissonClient.class);
        RStream<String, Object> stream = mock(RStream.class);
        org.mockito.Mockito.doReturn(stream).when(client).getStream(eq("risk:decision:events"));
        when(stream.add(any(StreamAddArgs.class))).thenThrow(new IllegalStateException("redis down"));
        RedisStreamRiskOutboxPublisher publisher = new RedisStreamRiskOutboxPublisher(client,
            new JsonMapper(), "risk:decision:events", 100);

        assertThrows(ServiceException.class, () -> publisher.publish(outboxEvent()));
    }

    private RiskOutboxEvent outboxEvent() {
        RiskOutboxEvent event = new RiskOutboxEvent();
        event.setEventId("DECISION_FINAL-100-1");
        event.setEventType("DECISION_FINAL");
        event.setAggregateType("DECISION");
        event.setAggregateId("100");
        event.setSceneCode("CREDIT");
        event.setRequestId("CA1");
        event.setSchemaVersion("1.0");
        event.setPayloadData("{\"decisionId\":100,\"requestId\":\"CA1\"}");
        event.setPayloadHash("hash");
        event.setHeadersJson("{\"attemptNo\":1}");
        event.setCreateTime(LocalDateTime.now());
        return event;
    }
}
