package com.folypay.mall.store;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.mapper.StoreOutboxMapper;
import com.folypay.mall.store.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreDeliveryServiceTest {
    @Mock private StoreAccessService accessService;
    @Mock private StoreOrderService orderService;
    @Mock private StoreEvidenceService evidenceService;
    @Mock private StoreEvidenceMapper evidenceMapper;
    @Mock private StoreDeliveryRequestMapper deliveryMapper;
    @Mock private StoreOutboxMapper outboxMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private IMallOrderService mallOrderService;
    @Mock private StoreAuditService auditService;
    @Mock private StoreChannelAdapter channelAdapter;
    @Mock private FoalOutboxService foalOutboxService;
    private StoreDeliveryService service;
    private MallOrder order;

    @BeforeEach
    void setUp() {
        service = new StoreDeliveryService(accessService, orderService, evidenceService, evidenceMapper, deliveryMapper,
            outboxMapper, orderMapper, mallOrderService, auditService, List.of(channelAdapter), foalOutboxService,
            new StoreWorkbenchProperties());
        order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setStoreId(2L);
        order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(accessService.require(any())).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        when(orderService.requireOrder("MO1", 2L)).thenReturn(order);
    }

    @Test
    void duplicateDeliveryReturnsFirstFactWithoutExternalSideEffects() {
        StoreDeliveryRequest existing = delivery("PROCESSING");
        when(deliveryMapper.selectOne(any())).thenReturn(existing);
        StoreWorkbenchModels.DeliveryResponse result = service.confirm("MO1", command());
        assertEquals("DR1", result.getDeliveryRequestId());
        verifyNoInteractions(mallOrderService, channelAdapter, outboxMapper);
        verify(orderMapper, never()).updateById(any(MallOrder.class));
    }

    @Test
    void failedEvidenceCheckCreatesNoOutboxOrRemoteEvent() {
        StoreEvidence evidence = new StoreEvidence();
        evidence.setOrderId(1L);
        evidence.setVersion(3);
        evidence.setConfirmationTokenHash(DigestUtil.sha256Hex("confirmation"));
        when(deliveryMapper.selectOne(any())).thenReturn(null);
        when(evidenceService.requireVersion(1L, 3)).thenReturn(evidence);
        when(evidenceMapper.findLatest(1L)).thenReturn(evidence);
        doThrow(new ServiceException("missing evidence")).when(evidenceService).assertDeliverable(order, evidence);
        assertThrows(ServiceException.class, () -> service.confirm("MO1", command()));
        verifyNoInteractions(mallOrderService, channelAdapter, outboxMapper);
        verify(deliveryMapper, never()).insert(any(StoreDeliveryRequest.class));
    }

    @Test
    void foalUnknownResultNeverTriggersCreditAndRemainsRecoverable() {
        order.setSource("FOAL");
        StoreDeliveryRequest existing = delivery("ACCEPTED");
        when(deliveryMapper.selectOne(any())).thenReturn(existing);
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(channelAdapter.channel()).thenReturn("FOAL");
        StoreChannelResult unknown = new StoreChannelResult();
        unknown.setStatus("UNKNOWN");
        when(channelAdapter.queryDelivery("MO1", "DR1")).thenReturn(unknown);
        assertThrows(ServiceException.class, () -> service.recover("MO1", "DR1"));
        verify(mallOrderService, never()).deliver(any());
        verify(mallOrderService, never()).reconcileLoan(any());
        assertEquals("PROCESSING", existing.getCurrentStatus());
        assertEquals("REMOTE_RESULT_UNKNOWN", existing.getRecoveryReason());
    }

    private StoreDeliveryRequest delivery(String status) {
        StoreDeliveryRequest delivery = new StoreDeliveryRequest();
        delivery.setDeliveryId(5L);
        delivery.setOrderId(1L);
        delivery.setStoreId(2L);
        delivery.setEmployeeId(10L);
        delivery.setDeliveryRequestId("DR1");
        delivery.setLoanRequestId("DR1");
        delivery.setEvidenceVersion(3);
        delivery.setBeforeStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        delivery.setCurrentStatus(status);
        return delivery;
    }

    private StoreWorkbenchModels.DeliveryCommand command() {
        StoreWorkbenchModels.DeliveryCommand command = new StoreWorkbenchModels.DeliveryCommand();
        command.setDeliveryRequestId("DR1");
        command.setEvidenceVersion(3);
        command.setConfirmationToken("confirmation");
        return command;
    }
}
