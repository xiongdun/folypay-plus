package com.folypay.mall.evidence;

import com.folypay.mall.evidence.domain.OrderEvidenceAccessAudit;
import com.folypay.mall.evidence.mapper.OrderEvidenceAccessAuditMapper;
import com.folypay.mall.evidence.service.OrderEvidenceAccessAuditService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class OrderEvidenceAccessAuditServiceTest {

    @Test
    void auditRecordsActorOrderActionAndTruncatesOversizedReasonWithoutContent() {
        OrderEvidenceAccessAuditMapper mapper = mock(OrderEvidenceAccessAuditMapper.class);
        OrderEvidenceAccessAuditService service = new OrderEvidenceAccessAuditService(mapper);
        String reason = "x".repeat(600);

        service.record("ADMIN", 88L, 10L, "ORDER-1", "VEHICLE", "STAMP", "PREVIEW", false, reason);

        ArgumentCaptor<OrderEvidenceAccessAudit> captor = ArgumentCaptor.forClass(OrderEvidenceAccessAudit.class);
        verify(mapper).insert(captor.capture());
        OrderEvidenceAccessAudit audit = captor.getValue();
        assertNotNull(audit.getAuditId());
        assertEquals("ADMIN", audit.getActorType());
        assertEquals(88L, audit.getActorId());
        assertEquals(10L, audit.getStoreId());
        assertEquals("ORDER-1", audit.getOrderNo());
        assertEquals("VEHICLE", audit.getCategory());
        assertEquals("STAMP", audit.getEvidenceCode());
        assertEquals("PREVIEW", audit.getAction());
        assertEquals("N", audit.getAllowed());
        assertEquals(500, audit.getReason().length());
        assertNotNull(audit.getRequestId());
        assertNotNull(audit.getCreateTime());
    }

    @Test
    void missingActorAndOrderUseSafeDefaults() {
        OrderEvidenceAccessAuditMapper mapper = mock(OrderEvidenceAccessAuditMapper.class);
        OrderEvidenceAccessAuditService service = new OrderEvidenceAccessAuditService(mapper);

        service.record(null, null, null, null, null, null, null, true, null);

        ArgumentCaptor<OrderEvidenceAccessAudit> captor = ArgumentCaptor.forClass(OrderEvidenceAccessAudit.class);
        verify(mapper).insert(captor.capture());
        OrderEvidenceAccessAudit audit = captor.getValue();
        assertTrue("UNKNOWN".equals(audit.getActorType()) && audit.getActorId() == 0L
            && "-".equals(audit.getOrderNo()) && "LIST".equals(audit.getAction()) && "Y".equals(audit.getAllowed()));
    }
}
