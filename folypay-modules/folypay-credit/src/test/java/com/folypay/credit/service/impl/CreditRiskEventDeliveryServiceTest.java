package com.folypay.credit.service.impl;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** 贷后事件批量逐项回执与恢复测试。 */
@ExtendWith(MockitoExtension.class)
class CreditRiskEventDeliveryServiceTest {

    @Mock
    private ICreditOutboxEventService outboxService;
    @Mock
    private RiskService riskService;

    private final JsonMapper jsonMapper = new JsonMapper();
    private CreditRiskEventDeliveryService deliveryService;

    @BeforeEach
    void setup() {
        deliveryService = new CreditRiskEventDeliveryService(outboxService, riskService, jsonMapper);
    }

    @Test
    void shouldCompleteAcceptedAndDuplicateAndRetryRejectedItem() {
        CreditOutboxEvent first = outbox(1L, "EVENT-1");
        CreditOutboxEvent second = outbox(2L, "EVENT-2");
        CreditOutboxEvent third = outbox(3L, "EVENT-3");
        when(outboxService.listPendingPostloan(100)).thenReturn(List.of(first, second, third));
        when(riskService.ingestEventBatch(anyList())).thenReturn(List.of(
            receipt("EVENT-1", "ACCEPTED"), receipt("EVENT-2", "DUPLICATE"), receipt("EVENT-3", "REJECTED")));

        assertEquals(2, deliveryService.compensate(100));

        verify(outboxService).saveEventReceipt(eq(1L), argThat(r -> "ACCEPTED".equals(r.getStatus())));
        verify(outboxService).saveEventReceipt(eq(2L), argThat(r -> "DUPLICATE".equals(r.getStatus())));
        verify(outboxService).saveEventReceipt(eq(3L), argThat(r -> "REJECTED".equals(r.getStatus())));
        verify(outboxService, never()).markRetry(eq(2L), anyString());
    }

    @Test
    void shouldRetryOnlyItemWithMissingReceiptAndKeepStableEventIds() {
        CreditOutboxEvent first = outbox(1L, "EVENT-1");
        CreditOutboxEvent second = outbox(2L, "EVENT-2");
        when(outboxService.listPendingPostloan(100)).thenReturn(List.of(first, second));
        when(riskService.ingestEventBatch(anyList())).thenAnswer(invocation -> {
            List<RemoteRiskEventBo> requests = invocation.getArgument(0);
            assertEquals(List.of("EVENT-1", "EVENT-2"), requests.stream().map(RemoteRiskEventBo::getEventId).toList());
            return Arrays.asList(receipt("EVENT-1", "ACCEPTED"), null);
        });

        assertEquals(1, deliveryService.compensate(100));

        verify(outboxService).saveEventReceipt(eq(1L), any());
        verify(outboxService, never()).saveEventReceipt(eq(2L), any());
        verify(outboxService).markRetry(eq(2L), contains("回执缺失"));
    }

    private CreditOutboxEvent outbox(Long id, String eventId) {
        RemoteRiskEventBo request = new RemoteRiskEventBo();
        request.setEventId(eventId);
        request.setEventType("REPAY_VERIFIED");
        request.setSceneCode("POSTLOAN");
        request.setBizType("REPAY");
        request.setBizId(id);
        request.setCustomerId(99L);
        request.setOccurredAt(LocalDateTime.of(2026, 12, 15, 12, 0));
        String payload = jsonMapper.writeValueAsString(request);
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(id);
        event.setEventId(eventId);
        event.setEventType(request.getEventType());
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        return event;
    }

    private RemoteRiskEventReceipt receipt(String eventId, String status) {
        RemoteRiskEventReceipt receipt = new RemoteRiskEventReceipt();
        receipt.setEventId(eventId);
        receipt.setStatus(status);
        receipt.setDuplicated("DUPLICATE".equals(status));
        return receipt;
    }
}
