package com.folypay.mall.integration.foal;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.integration.foal.service.MallFoalDeliveryFactHandler;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.mall.domain.vo.MallOrderVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 外部已交付事实进入本地用信前的统一证据门禁。 */
@ExtendWith(MockitoExtension.class)
class MallFoalDeliveryFactHandlerTest {
    private static final String VIN = "1M8GDM9AXKP042788";

    @Mock private MallOrderMapper orderMapper;
    @Mock private IMallOrderService orderService;
    @Mock private StoreDeliveryRequestMapper deliveryMapper;
    @Mock private StoreEvidenceMapper evidenceMapper;
    @Mock private LambdaCrudChainWrapper<MallOrder, MallOrderVo> orderQuery;
    private MallFoalDeliveryFactHandler handler;
    private MallOrder order;
    private StoreDeliveryRequest delivery;
    private StoreEvidence evidence;

    @BeforeEach
    void setUp() {
        handler = new MallFoalDeliveryFactHandler(orderMapper, orderService, deliveryMapper, evidenceMapper);
        order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setSource("FOAL");
        order.setVehicleVin(VIN);
        order.setLoanRequestId("DR1");
        order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        delivery = new StoreDeliveryRequest();
        delivery.setOrderId(1L);
        delivery.setDeliveryRequestId("DR1");
        delivery.setEvidenceVersion(3);
        evidence = new StoreEvidence();
        evidence.setOrderId(1L);
        evidence.setVersion(3);
        evidence.setStatus("LOCKED");
        evidence.setVin(VIN);
        when(orderMapper.lambda()).thenReturn(orderQuery);
        when(orderQuery.eq(any(), any())).thenReturn(orderQuery);
        when(orderQuery.one()).thenReturn(order);
        when(deliveryMapper.selectOne(any())).thenReturn(delivery);
        when(evidenceMapper.selectOne(any())).thenReturn(evidence);
    }

    @Test
    void verifiedExternalFactAdvancesOnlyTheOriginalLockedDeliveryRequest() {
        handler.confirmExternalDelivery("MO1", "DR1", "EVT1", VIN);
        verify(orderService, times(1)).deliver(1L);
    }

    @Test
    void mismatchedVinRequestSourceOrUnlockedEvidenceNeverTriggersCredit() {
        assertThrows(ServiceException.class,
            () -> handler.confirmExternalDelivery("MO1", "DR1", "EVT1", "1HGCM82633A004352"));
        evidence.setStatus("DRAFT");
        assertThrows(ServiceException.class,
            () -> handler.confirmExternalDelivery("MO1", "DR1", "EVT1", VIN));
        evidence.setStatus("LOCKED");
        order.setSource("STORE_PC");
        assertThrows(ServiceException.class,
            () -> handler.confirmExternalDelivery("MO1", "DR1", "EVT1", VIN));
        order.setSource("FOAL");
        order.setLoanRequestId("OTHER");
        assertThrows(ServiceException.class,
            () -> handler.confirmExternalDelivery("MO1", "DR1", "EVT1", VIN));
        verifyNoInteractions(orderService);
    }
}
