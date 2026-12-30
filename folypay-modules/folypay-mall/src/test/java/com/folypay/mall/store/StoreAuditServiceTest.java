package com.folypay.mall.store;

import com.folypay.mall.store.domain.StoreOperationAudit;
import com.folypay.mall.store.mapper.StoreOperationAuditMapper;
import com.folypay.mall.store.service.StoreAuditService;
import com.folypay.mall.store.service.StoreSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class StoreAuditServiceTest {
    @Mock private StoreOperationAuditMapper auditMapper;

    @Test
    void recordPersistsActorMetadataAndMasksSensitiveValues() {
        StoreAuditService service = new StoreAuditService(auditMapper);

        service.record(new StoreSession(10L, 2L, Set.of("store:*")), 1L, "REQ-1", "CLAIM", 3,
            "UNCLAIMED", "CLAIMED", null,
            "phoneMatched=true,phone=5512345678,vin=1HGCM82633A004352,token=abc，authorization: Bearer x");

        ArgumentCaptor<StoreOperationAudit> captor = ArgumentCaptor.forClass(StoreOperationAudit.class);
        verify(auditMapper).insert(captor.capture());
        StoreOperationAudit audit = captor.getValue();
        assertEquals(10L, audit.getEmployeeId());
        assertEquals(2L, audit.getStoreId());
        assertEquals("CLAIM", audit.getAction());
        assertEquals("UNCLAIMED", audit.getBeforeStatus());
        assertEquals("CLAIMED", audit.getAfterStatus());
        assertTrue(audit.getDetail().contains("phoneMatched=true"));
        assertFalse(audit.getDetail().contains("5512345678"));
        assertFalse(audit.getDetail().contains("1HGCM82633A004352"));
        assertFalse(audit.getDetail().contains("Bearer x"));
        assertTrue(audit.getDetail().contains("phone=***"));
        assertNotNull(audit.getCreateTime());
    }

    @Test
    void recordTruncatesLongDetailAndAcceptsNullableSession() {
        StoreAuditService service = new StoreAuditService(auditMapper);

        service.record(null, 1L, null, "SYSTEM", null, null, null, null, "x".repeat(600));

        ArgumentCaptor<StoreOperationAudit> captor = ArgumentCaptor.forClass(StoreOperationAudit.class);
        verify(auditMapper).insert(captor.capture());
        assertNull(captor.getValue().getEmployeeId());
        assertEquals(500, captor.getValue().getDetail().length());
    }

    @Test
    void normalAuditsJoinCallerTransactionWhileIndependentFailureAuditsRequireNewTransaction() throws Exception {
        Method record = StoreAuditService.class.getMethod("record", StoreSession.class, Long.class, String.class,
            String.class, Integer.class, String.class, String.class, String.class, String.class);
        Method recordIndependent = StoreAuditService.class.getMethod("recordIndependent", StoreSession.class,
            Long.class, String.class, String.class, Integer.class, String.class, String.class, String.class,
            String.class);

        assertEquals(Propagation.REQUIRED, record.getAnnotation(Transactional.class).propagation());
        assertEquals(Propagation.REQUIRES_NEW, recordIndependent.getAnnotation(Transactional.class).propagation());
    }
}
