package com.folypay.mall.store;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.mall.api.domain.store.RemoteStoreUploadSessionVo;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.store.domain.StoreUploadSession;
import com.folypay.mall.store.domain.StoreUploadTicket;
import com.folypay.mall.store.mapper.StoreUploadSessionMapper;
import com.folypay.mall.store.mapper.StoreUploadTicketMapper;
import com.folypay.mall.store.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoreUploadServiceTest {
    @Mock private StoreAccessService accessService;
    @Mock private StoreOrderService orderService;
    @Mock private StoreUploadTicketMapper ticketMapper;
    @Mock private StoreUploadSessionMapper sessionMapper;
    @Mock private MallStoreMapper storeMapper;
    @Mock private StoreEvidenceService evidenceService;
    @Mock private StoreAuditService auditService;

    @Test
    void pcPollingReturnsUsedStatusWithoutRawTicket() {
        StoreUploadService service = service();
        when(accessService.require(any())).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        MallOrder order = order();
        when(orderService.requireOrder("MO1", 2L)).thenReturn(order);
        StoreUploadTicket ticket = new StoreUploadTicket();
        ticket.setGeneration(3);
        ticket.setStatus("REDEEMED");
        ticket.setTicketHash("a".repeat(64));
        ticket.setExpireAt(MallTime.now().plusMinutes(1));
        when(ticketMapper.selectOne(any())).thenReturn(ticket);
        StoreWorkbenchModels.TicketStatusResponse result = service.currentTicket("MO1");
        assertEquals("USED", result.getStatus());
        assertEquals(3, result.getGeneration());
        assertEquals(MallTime.toEpochMilli(ticket.getExpireAt()), result.getExpiresAtEpochMs());
        assertTrue(java.util.Arrays.stream(result.getClass().getDeclaredFields())
            .noneMatch(field -> field.getName().equals("ticket")));
    }

    @Test
    void newTicketAndExchangeReturnAbsoluteExpiryForCrossTimezoneClients() {
        StoreUploadService service = service();
        when(accessService.require(any())).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        when(orderService.requireOrder("MO1", 2L)).thenReturn(order());
        when(ticketMapper.selectOne(any())).thenReturn(null);
        StoreWorkbenchModels.TicketResponse created = service.createTicket("MO1");
        assertTrue(created.getExpiresAtEpochMs() > System.currentTimeMillis());
        assertEquals(MallTime.toEpochMilli(created.getExpiresAt()), created.getExpiresAtEpochMs());
    }

    @Test
    void uploadSessionCannotReadAnotherOrder() {
        StoreUploadService service = service();
        StoreUploadSession session = new StoreUploadSession();
        session.setOrderId(1L);
        session.setSessionHash(DigestUtil.sha256Hex("raw-session"));
        session.setStatus("ACTIVE");
        session.setExpireAt(MallTime.now().plusMinutes(10));
        session.setActions("EVIDENCE_READ,EVIDENCE_WRITE,FILE_UPLOAD,FILE_READ");
        when(sessionMapper.selectOne(any())).thenReturn(session);
        MallStore store = new MallStore();
        store.setStoreId(2L);
        store.setStatus(EnableStatusEnum.ENABLE.getCode());
        when(storeMapper.selectById(2L)).thenReturn(store);
        StoreUploadTicket ticket = new StoreUploadTicket();
        ticket.setStoreId(2L);
        when(ticketMapper.selectOne(any())).thenReturn(ticket);
        when(orderService.requireOrder(1L, 2L)).thenReturn(order());
        RemoteStoreUploadSessionVo result = service.validate("raw-session", "OTHER", "EVIDENCE_READ");
        assertFalse(result.isValid());
        assertNull(result.getOrderNo());
    }

    private StoreUploadService service() {
        return new StoreUploadService(accessService, orderService, ticketMapper, sessionMapper,
            new StoreWorkbenchProperties(), storeMapper, evidenceService, auditService);
    }

    private MallOrder order() {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setStoreId(2L);
        return order;
    }
}
