package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.outbox.HttpRiskOutboxPublisher;
import com.folypay.risk.core.outbox.RiskOutboxPublisher;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("风险Outbox可靠投递、死信与人工重投")
class RiskOutboxDispatchServiceTest {

    private final RiskOutboxEventMapper mapper = mock(RiskOutboxEventMapper.class);
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 26, 12, 0);

    @Test
    @DisplayName("投递失败按指数退避、超限转死信、人工重投复用同一事件编号并最终成功")
    void shouldRetryWithBackoffThenDeadLetterAndManualReplay() {
        AtomicReference<RiskOutboxEvent> current = new AtomicReference<>(event(1L, "DECISION_FINAL-900-1", "PENDING", 0, 2));
        List<String> deliveredEventIds = new ArrayList<>();
        List<String> deliveredPayloads = new ArrayList<>();
        RiskOutboxPublisher publisher = event -> {
            deliveredEventIds.add(event.getEventId());
            deliveredPayloads.add(event.getPayloadData());
            if (deliveredEventIds.size() <= 2) {
                throw new IllegalStateException("credit callback timeout");
            }
        };
        when(mapper.selectDue(any())).thenAnswer(invocation -> List.of(current.get()));
        when(mapper.claim(eq(1L), anyInt(), eq(now))).thenReturn(1);
        when(mapper.markSuccess(1L, now)).thenReturn(1);
        when(mapper.markFailure(eq(1L), anyInt(), anyString(), any(), eq(now), anyString())).thenReturn(1);
        RiskOutboxDispatchService service = new RiskOutboxDispatchService(mapper, publisher);

        RiskOutboxDispatchService.OutboxDispatchResult first = service.dispatchDue(now, 10);
        verify(mapper).markFailure(eq(1L), eq(1), eq("FAIL"), eq(now.plusSeconds(5)), eq(now),
            eq("credit callback timeout"));

        current.set(event(1L, "DECISION_FINAL-900-1", "FAIL", 1, 2));
        RiskOutboxDispatchService.OutboxDispatchResult second = service.dispatchDue(now, 10);
        verify(mapper).markFailure(eq(1L), eq(2), eq("DEAD"), isNull(), eq(now), eq("credit callback timeout"));

        when(mapper.selectById(1L)).thenReturn(current.get(), event(1L, "DECISION_FINAL-900-1", "PENDING", 0, 2));
        when(mapper.resetForManualReplay(1L, now)).thenReturn(1);
        RiskOutboxEvent replayed = service.manualReplay(1L, now);
        assertEquals("PENDING", replayed.getPublishStatus());
        assertEquals(0, replayed.getRetryCount());

        current.set(event(1L, "DECISION_FINAL-900-1", "PENDING", 0, 2));
        RiskOutboxDispatchService.OutboxDispatchResult third = service.dispatchDue(now, 10);
        verify(mapper).markSuccess(1L, now);

        assertAll(
            () -> assertEquals(0, first.delivered()),
            () -> assertEquals(1, first.failed()),
            () -> assertEquals(1, second.dead()),
            () -> assertEquals(1, third.delivered()),
            () -> assertEquals(List.of("DECISION_FINAL-900-1", "DECISION_FINAL-900-1", "DECISION_FINAL-900-1"),
                deliveredEventIds),
            () -> assertTrue(deliveredPayloads.stream().allMatch("{\"riskResult\":\"PASS\"}"::equals)),
            () -> verify(mapper, never()).insert(any(RiskOutboxEvent.class))
        );
    }

    @Test
    @DisplayName("服务重启遗留发送中事件被恢复续投，已成功事件拒绝重复重投")
    void shouldRecoverStuckSendingAndRejectReplayOfSuccess() {
        when(mapper.recoverStuckSending(now.minusMinutes(5), now)).thenReturn(1);
        when(mapper.selectDue(now)).thenReturn(List.of());
        RiskOutboxDispatchService service = new RiskOutboxDispatchService(mapper, event -> { });
        RiskOutboxDispatchService.OutboxDispatchResult result = service.dispatchDue(now, 10);
        assertEquals(1, result.recovered());

        RiskOutboxEvent success = event(2L, "REVIEW_CALLBACK-900-1", "SUCCESS", 0, 10);
        when(mapper.selectById(2L)).thenReturn(success);
        ServiceException exception = assertThrows(ServiceException.class, () -> service.manualReplay(2L, now));
        assertTrue(exception.getMessage().contains("不可重复重投"));
        assertNull(success.getLastError());
    }

    @Test
    @DisplayName("未配置真实投递地址时显式失败，不标记发布成功")
    void shouldFailExplicitlyWhenPublisherNotConfigured() {
        HttpRiskOutboxPublisher publisher = new HttpRiskOutboxPublisher("");
        ServiceException exception = assertThrows(ServiceException.class, () -> publisher.publish(event(3L,
            "DECISION_FINAL-901-1", "PENDING", 0, 10)));
        assertTrue(exception.getMessage().contains("未配置"));
    }

    @Test
    @DisplayName("投递结果计入重试与死信指标")
    void shouldRecordDispatchMetrics() {
        when(mapper.selectDue(now)).thenReturn(List.of(event(5L, "DECISION_FINAL-905-1", "PENDING", 0, 1)));
        when(mapper.claim(eq(5L), anyInt(), eq(now))).thenReturn(1);
        when(mapper.markFailure(eq(5L), anyInt(), anyString(), any(), eq(now), anyString())).thenReturn(1);
        io.micrometer.core.instrument.simple.SimpleMeterRegistry registry =
            new io.micrometer.core.instrument.simple.SimpleMeterRegistry();
        RiskOutboxDispatchService service = new RiskOutboxDispatchService(mapper, event -> {
            throw new IllegalStateException("redis down");
        });
        org.springframework.test.util.ReflectionTestUtils.setField(service, "meterRegistry", registry);

        RiskOutboxDispatchService.OutboxDispatchResult result = service.dispatchDue(now, 10);

        assertEquals(1, result.dead());
        assertEquals(1.0, registry.get("risk_outbox_dispatch_total").tag("result", "dead").counter().count());
    }

    private RiskOutboxEvent event(Long id, String eventId, String status, int retryCount, int maxRetry) {
        RiskOutboxEvent event = new RiskOutboxEvent();
        event.setOutboxId(id);
        event.setEventId(eventId);
        event.setEventType("DECISION_FINAL");
        event.setAggregateType("DECISION");
        event.setAggregateId("900");
        event.setSceneCode("LIMIT_ADJUST");
        event.setRequestId("REQ-900");
        event.setPayloadData("{\"riskResult\":\"PASS\"}");
        event.setPayloadHash("hash");
        event.setPublishStatus(status);
        event.setRetryCount(retryCount);
        event.setMaxRetryCount(maxRetry);
        event.setVersion(0);
        event.setAvailableTime(now.minusMinutes(1));
        event.setNextRetryTime(now.minusMinutes(1));
        return event;
    }
}
