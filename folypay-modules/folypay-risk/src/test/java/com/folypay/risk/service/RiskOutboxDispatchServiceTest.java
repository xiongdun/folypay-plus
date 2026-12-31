package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.outbox.HttpRiskOutboxPublisher;
import com.folypay.risk.core.outbox.RiskOutboxPublisher;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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

        when(mapper.selectById(1L)).thenReturn(current.get(), event(1L, "DECISION_FINAL-900-1", "PENDING", 0, 2),
            event(1L, "DECISION_FINAL-900-1", "SUCCESS", 0, 2));
        when(mapper.resetForManualReplay(1L, now)).thenReturn(1);
        RiskOutboxEvent replayed = service.manualReplay(1L, now);
        verify(mapper).markSuccess(1L, now);
        assertEquals("SUCCESS", replayed.getPublishStatus());

        assertAll(
            () -> assertEquals(0, first.delivered()),
            () -> assertEquals(1, first.failed()),
            () -> assertEquals(1, second.dead()),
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

    @Test
    @DisplayName("无事务时新写入事件立即抢占并发布，成功后记录发布状态")
    void shouldDispatchImmediatelyWhenNoTransaction() {
        when(mapper.selectById(7L)).thenReturn(event(7L, "DECISION_FINAL-907-1", "PENDING", 0, 10));
        when(mapper.claim(eq(7L), eq(0), any(LocalDateTime.class))).thenReturn(1);
        when(mapper.markSuccess(eq(7L), any(LocalDateTime.class))).thenReturn(1);
        AtomicReference<String> publishedEventId = new AtomicReference<>();
        RiskOutboxDispatchService service = new RiskOutboxDispatchService(mapper,
            event -> publishedEventId.set(event.getEventId()));

        service.dispatchAfterCommit(7L);

        assertEquals("DECISION_FINAL-907-1", publishedEventId.get());
        verify(mapper).claim(eq(7L), eq(0), any(LocalDateTime.class));
        verify(mapper).markSuccess(eq(7L), any(LocalDateTime.class));
        verify(mapper, never()).markFailure(any(), anyInt(), anyString(), any(), any(), anyString());
    }

    @Test
    @DisplayName("数据库时间精度向上舍入数千纳秒时，提交后即时投递不被误判为未到期")
    void shouldTolerateDatabaseTimestampRoundingDuringImmediateDispatch() {
        RiskOutboxEvent rounded = event(10L, "REVIEW_CALLBACK-900-1", "PENDING", 0, 10);
        rounded.setAvailableTime(now.plusNanos(500));
        rounded.setNextRetryTime(null);
        when(mapper.selectById(10L)).thenReturn(rounded);
        when(mapper.claim(eq(10L), eq(0), eq(now))).thenReturn(1);
        when(mapper.markSuccess(10L, now)).thenReturn(1);
        AtomicReference<String> publishedEventId = new AtomicReference<>();
        RiskOutboxDispatchService service = new RiskOutboxDispatchService(mapper,
            event -> publishedEventId.set(event.getEventId()));

        assertTrue(service.dispatchEventNow(10L, now));
        assertEquals("REVIEW_CALLBACK-900-1", publishedEventId.get());
        verify(mapper).markSuccess(10L, now);
    }

    @Test
    @DisplayName("存在本地事务时事件仅在提交后发布，提交前不读取或发布")
    void shouldDispatchOnlyAfterTransactionCommit() {
        when(mapper.selectById(8L)).thenReturn(event(8L, "DECISION_FINAL-908-1", "PENDING", 0, 10));
        when(mapper.claim(eq(8L), eq(0), any(LocalDateTime.class))).thenReturn(1);
        when(mapper.markSuccess(eq(8L), any(LocalDateTime.class))).thenReturn(1);
        AtomicReference<String> publishedEventId = new AtomicReference<>();
        RiskOutboxDispatchService service = new RiskOutboxDispatchService(mapper,
            event -> publishedEventId.set(event.getEventId()));
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            service.dispatchAfterCommit(8L);
            verify(mapper, never()).selectById(8L);
            assertNull(publishedEventId.get());

            List<TransactionSynchronization> synchronizations =
                TransactionSynchronizationManager.getSynchronizations();
            synchronizations.forEach(TransactionSynchronization::afterCommit);

            assertEquals("DECISION_FINAL-908-1", publishedEventId.get());
            verify(mapper).claim(eq(8L), eq(0), any(LocalDateTime.class));
            verify(mapper).markSuccess(eq(8L), any(LocalDateTime.class));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    @DisplayName("即时投递查询异常被隔离，不影响已提交决策流程")
    void shouldSwallowImmediateDispatchFailure() {
        when(mapper.selectById(9L)).thenThrow(new IllegalStateException("db unavailable"));
        RiskOutboxDispatchService service = new RiskOutboxDispatchService(mapper, event -> {
        });

        assertDoesNotThrow(() -> service.dispatchAfterCommit(9L));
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
