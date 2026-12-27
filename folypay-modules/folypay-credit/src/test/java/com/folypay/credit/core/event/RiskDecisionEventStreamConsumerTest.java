package com.folypay.credit.core.event;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionEvent;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.redisson.api.RStream;
import org.redisson.api.RedissonClient;
import org.redisson.api.stream.AutoClaimResult;
import org.redisson.api.stream.PendingResult;
import org.redisson.api.stream.StreamAddArgs;
import org.redisson.api.stream.StreamConsumer;
import org.redisson.api.stream.StreamGroup;
import org.redisson.api.stream.StreamMessageId;
import org.redisson.api.stream.StreamReadGroupArgs;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RiskDecisionEventStreamConsumerTest {

    private final JsonMapper jsonMapper = new JsonMapper();

    @Test
    @SuppressWarnings("unchecked")
    void acknowledgesSuccessfulEvent() {
        CreditRiskEventService eventService = mock(CreditRiskEventService.class);
        RedissonClient client = mock(RedissonClient.class);
        RStream<String, Object> stream = mock(RStream.class);
        RStream<String, Object> dlq = mock(RStream.class);
        org.mockito.Mockito.doReturn(stream).when(client).getStream("risk:decision:events");
        org.mockito.Mockito.doReturn(dlq).when(client).getStream("risk:decision:events:dlq");
        AutoClaimResult<String, Object> claimed = mock(AutoClaimResult.class);
        when(claimed.getMessages()).thenReturn(Map.of());
        when(stream.autoClaim(anyString(), anyString(), anyLong(), any(), any(), anyInt())).thenReturn(claimed);
        Map<StreamMessageId, Map<String, Object>> batch = Map.of(
            new StreamMessageId(1L, 0L), Map.of("message", messageJson("DECISION_FINAL", 10L, "CA1")));
        AtomicBoolean delivered = new AtomicBoolean(false);
        when(stream.readGroup(anyString(), anyString(), any(StreamReadGroupArgs.class))).thenAnswer(invocation -> {
            if (delivered.compareAndSet(false, true)) {
                return batch;
            }
            Thread.sleep(50L);
            return Map.of();
        });
        CountDownLatch handled = new CountDownLatch(1);
        org.mockito.Mockito.doAnswer(invocation -> {
            handled.countDown();
            return null;
        }).when(eventService).handle(any(RemoteRiskDecisionEvent.class));

        RiskDecisionEventStreamConsumer consumer = consumer(client, eventService, 2);
        consumer.start();
        try {
            verify(stream, timeout(5000)).ack("credit-risk-decision", new StreamMessageId(1L, 0L));
            verify(eventService, timeout(5000)).handle(any(RemoteRiskDecisionEvent.class));
        } finally {
            consumer.stop();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void requeuesRetryableFailureAndDeadLettersPermanentFailure() {
        CreditRiskEventService eventService = mock(CreditRiskEventService.class);
        doThrow(new IllegalStateException("db down")).when(eventService).handle(any(RemoteRiskDecisionEvent.class));
        RedissonClient client = mock(RedissonClient.class);
        RStream<String, Object> stream = mock(RStream.class);
        RStream<String, Object> dlq = mock(RStream.class);
        org.mockito.Mockito.doReturn(stream).when(client).getStream("risk:decision:events");
        org.mockito.Mockito.doReturn(dlq).when(client).getStream("risk:decision:events:dlq");
        AutoClaimResult<String, Object> claimed = mock(AutoClaimResult.class);
        when(claimed.getMessages()).thenReturn(Map.of());
        when(stream.autoClaim(anyString(), anyString(), anyLong(), any(), any(), anyInt())).thenReturn(claimed);
        Map<StreamMessageId, Map<String, Object>> batch = Map.of(
            new StreamMessageId(1L, 0L), Map.of("message", messageJson("DECISION_FINAL", 10L, "CA1")));
        AtomicBoolean delivered = new AtomicBoolean(false);
        when(stream.readGroup(anyString(), anyString(), any(StreamReadGroupArgs.class))).thenAnswer(invocation -> {
            if (delivered.compareAndSet(false, true)) {
                return batch;
            }
            Thread.sleep(50L);
            return Map.of();
        });

        RiskDecisionEventStreamConsumer consumer = consumer(client, eventService, 5);
        consumer.start();
        try {
            ArgumentCaptor<StreamAddArgs<String, Object>> captor = ArgumentCaptor.forClass(StreamAddArgs.class);
            verify(stream, timeout(5000)).add(captor.capture());
            assertNotNull(captor.getValue());
            verify(stream, timeout(5000)).ack(eq("credit-risk-decision"), eq(new StreamMessageId(1L, 0L)));
        } finally {
            consumer.stop();
        }

        CreditRiskEventService permanent = mock(CreditRiskEventService.class);
        doThrow(new CreditRiskEventService.PermanentEventException("hash mismatch"))
            .when(permanent).handle(any(RemoteRiskDecisionEvent.class));
        RStream<String, Object> stream2 = mock(RStream.class);
        RStream<String, Object> dlq2 = mock(RStream.class);
        org.mockito.Mockito.doReturn(stream2).when(client).getStream("risk:decision:events");
        org.mockito.Mockito.doReturn(dlq2).when(client).getStream("risk:decision:events:dlq");
        AutoClaimResult<String, Object> claimed2 = mock(AutoClaimResult.class);
        when(claimed2.getMessages()).thenReturn(Map.of());
        when(stream2.autoClaim(anyString(), anyString(), anyLong(), any(), any(), anyInt())).thenReturn(claimed2);
        AtomicBoolean delivered2 = new AtomicBoolean(false);
        when(stream2.readGroup(anyString(), anyString(), any(StreamReadGroupArgs.class))).thenAnswer(invocation -> {
            if (delivered2.compareAndSet(false, true)) {
                return batch;
            }
            Thread.sleep(50L);
            return Map.of();
        });
        RiskDecisionEventStreamConsumer consumer2 = consumer(client, permanent, 5);
        consumer2.start();
        try {
            verify(dlq2, timeout(5000)).add(any(StreamAddArgs.class));
            verify(stream2, timeout(5000)).ack("credit-risk-decision", new StreamMessageId(1L, 0L));
        } finally {
            consumer2.stop();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void registersStreamMetricsAndHealthIndicator() {
        CreditRiskEventService eventService = mock(CreditRiskEventService.class);
        RedissonClient client = mock(RedissonClient.class);
        RStream<String, Object> stream = mock(RStream.class);
        RStream<String, Object> dlq = mock(RStream.class);
        org.mockito.Mockito.doReturn(stream).when(client).getStream("risk:decision:events");
        org.mockito.Mockito.doReturn(dlq).when(client).getStream("risk:decision:events:dlq");
        AutoClaimResult<String, Object> claimed = mock(AutoClaimResult.class);
        when(claimed.getMessages()).thenReturn(Map.of());
        when(stream.autoClaim(anyString(), anyString(), anyLong(), any(), any(), anyInt())).thenReturn(claimed);
        when(stream.readGroup(anyString(), anyString(), any(StreamReadGroupArgs.class))).thenReturn(Map.of());
        when(stream.isExists()).thenReturn(true);
        when(stream.size()).thenReturn(42L);
        when(dlq.size()).thenReturn(1L);
        when(stream.getPendingInfo("credit-risk-decision"))
            .thenReturn(new PendingResult(3L, new StreamMessageId(1L, 0L), new StreamMessageId(2L, 0L), Map.of()));
        when(stream.listGroups()).thenReturn(List.of(
            new StreamGroup("credit-risk-decision", 3, 1, StreamMessageId.MIN, 10, 7)));
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RiskDecisionEventStreamConsumer consumer = consumer(client, eventService, 2);
        String consumerName = (String) ReflectionTestUtils.getField(consumer, "consumerName");
        when(stream.listConsumers("credit-risk-decision")).thenReturn(List.of(
            new StreamConsumer(consumerName, 2, 0L, 0L)));
        ReflectionTestUtils.setField(consumer, "meterRegistry", registry);
        consumer.start();
        try {
            assertEquals(42.0, registry.get("credit_risk_event_stream_length").tag("stream", "events")
                .gauge().value());
            assertEquals(1.0, registry.get("credit_risk_event_stream_length").tag("stream", "dlq")
                .gauge().value());
            assertEquals(3.0, registry.get("credit_risk_event_stream_pending").tag("group", "credit-risk-decision")
                .gauge().value());
            assertEquals(7.0, registry.get("credit_risk_event_stream_lag").tag("group", "credit-risk-decision")
                .gauge().value());
            assertEquals(2.0, registry.get("credit_risk_event_consumer_pending").tag("consumer", consumerName)
                .gauge().value());
            assertTrue(consumer.isHealthy());
            assertTrue(new RiskDecisionEventStreamHealthIndicator(consumer).health().getStatus().getCode()
                .equals("UP"));
            assertFalse(new RiskDecisionEventStreamHealthIndicator(consumer).health().getStatus().getCode()
                .equals("DOWN"));
        } finally {
            consumer.stop();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void marksHealthDownWhenStartupFails() {
        RedissonClient client = mock(RedissonClient.class);
        when(client.getStream(anyString())).thenThrow(new IllegalStateException("redis unavailable"));
        RiskDecisionEventStreamConsumer consumer = consumer(client, mock(CreditRiskEventService.class), 2);
        consumer.start();
        assertFalse(consumer.isHealthy());
        assertNotNull(consumer.getStartupError());
        assertEquals("DOWN", new RiskDecisionEventStreamHealthIndicator(consumer).health().getStatus().getCode());
    }

    private RiskDecisionEventStreamConsumer consumer(RedissonClient client, CreditRiskEventService eventService,
                                                    int maxAttempts) {
        return new RiskDecisionEventStreamConsumer(client, eventService, jsonMapper,
            "risk:decision:events", "credit-risk-decision", "risk:decision:events:dlq",
            10, Duration.ofMillis(10), Duration.ofSeconds(1), 10, maxAttempts, 100);
    }

    private String messageJson(String eventType, Long decisionId, String requestId) {
        RemoteRiskDecisionVo payload = new RemoteRiskDecisionVo();
        payload.setDecisionId(decisionId);
        payload.setRequestId(requestId);
        payload.setProcessStatus("SUCCESS");
        payload.setRiskResult("PASS");
        payload.setFinalFlag(true);
        String json = jsonMapper.writeValueAsString(payload);
        RemoteRiskDecisionEvent event = new RemoteRiskDecisionEvent();
        event.setEventId(eventType + "-" + decisionId + "-1");
        event.setEventType(eventType);
        event.setSceneCode("CREDIT");
        event.setRequestId(requestId);
        event.setDecisionId(decisionId);
        event.setPayloadData(json);
        event.setPayloadHash(EncryptUtils.encryptBySha256(json));
        return jsonMapper.writeValueAsString(event);
    }
}
