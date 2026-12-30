package com.folypay.mall.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreAuditService;
import com.folypay.mall.store.service.StoreChannelAdapter;
import com.folypay.mall.store.service.StoreDeliveryService;
import com.folypay.mall.store.service.StoreEvidenceService;
import com.folypay.mall.store.service.StoreOrderService;
import com.folypay.mall.store.service.StorePickupService;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import com.folypay.mall.store.service.StoreWorkbenchProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StorePickupServiceTest {
    private static final String VIN = "1HGCM82633A004352";

    @Mock private StoreAccessService accessService;
    @Mock private StoreOrderService orderService;
    @Mock private StoreEvidenceService evidenceService;
    @Mock private StoreEvidenceMapper evidenceMapper;
    @Mock private StoreDeliveryService deliveryService;
    @Mock private StoreDeliveryRequestMapper deliveryRequestMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private StoreAuditService auditService;
    @Mock private StoreChannelAdapter foalAdapter;

    private StoreWorkbenchProperties properties;
    private StorePickupService service;
    private MallOrder order;

    @BeforeEach
    void setUp() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
            com.folypay.mall.domain.MallOrder.class);
        properties = new StoreWorkbenchProperties();
        service = new StorePickupService(accessService, orderService, evidenceService, evidenceMapper, deliveryService,
            deliveryRequestMapper, orderMapper, auditService, List.of(foalAdapter), properties);
        when(accessService.require("store:delivery:create"))
            .thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MS-1");
        order.setStoreId(2L);
        order.setSource("STORE_ASSISTED");
        order.setPayType(PayTypeEnum.FULL.getCode());
        order.setStatus(OrderStatusEnum.UNPAID.getCode());
        order.setContactName("Ana López");
        order.setContactPhone("5512345678");
        order.setTotalAmount(new BigDecimal("10000"));
        order.setDownPayment(BigDecimal.ZERO);
        order.setInstallmentAmount(BigDecimal.ZERO);
        order.setInstallmentTerm(0);
        when(orderService.requireOrder("MS-1", 2L)).thenReturn(order);
    }

    @Test
    void rejectsInvalidVinAndMissingConfirmationsBeforeSideEffects() {
        when(deliveryRequestMapper.selectOne(any())).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
            () -> service.confirmPickup("MS-1", request("DEL-1", VIN, false, true)));
        assertEquals("请先勾选已核对客户本人身份和已收到首付款", missing.getMessage());

        ServiceException invalid = assertThrows(ServiceException.class,
            () -> service.confirmPickup("MS-1", request("DEL-1", "1HGCM82633A00I352", true, true)));
        assertEquals("请输入有效的17位车辆识别码VIN（不含I/O/Q）", invalid.getMessage());
        verifyNoInteractions(evidenceService, deliveryService, foalAdapter);
    }

    @Test
    void foalMismatchAllowsCorrectedVinRetryAndPassesEvidenceToDelivery() {
        properties.setEmployeeChannel("FOAL");
        when(deliveryRequestMapper.selectOne(any())).thenReturn(null);
        when(foalAdapter.channel()).thenReturn("FOAL");
        when(foalAdapter.validateVehicle("MS-1", VIN))
            .thenThrow(new ServiceException("FOAL 车辆 VIN、车型或订单归属不匹配"))
            .thenReturn(true);
        when(evidenceMapper.findLatest(1L)).thenReturn(null);
        StoreWorkbenchModels.EvidenceResponse saved = new StoreWorkbenchModels.EvidenceResponse();
        saved.setVersion(1);
        when(evidenceService.saveEvidence(eq("MS-1"), any(), eq(false))).thenReturn(saved);
        StoreWorkbenchModels.PrecheckResponse precheck = new StoreWorkbenchModels.PrecheckResponse();
        precheck.setCanDeliver(true);
        precheck.setEvidenceVersion(1);
        precheck.setConfirmationToken("token-1");
        when(evidenceService.precheck("MS-1")).thenReturn(precheck);
        StoreWorkbenchModels.DeliveryResponse delivery = new StoreWorkbenchModels.DeliveryResponse();
        delivery.setOrderNo("MS-1");
        delivery.setStatus("ACCEPTED");
        when(deliveryService.confirmPickup(eq("MS-1"), any(), eq(true), eq(true))).thenReturn(delivery);

        StoreWorkbenchModels.PickupRequest request = request("DEL-1", VIN.toLowerCase(), true, true);
        request.setEmergencyContactName("Luis");
        request.setEmergencyContactPhone("5511111111");
        request.setEmergencyContactRelationship("Hermano");

        ServiceException mismatch = assertThrows(ServiceException.class, () -> service.confirmPickup("MS-1", request));
        assertEquals("VIN校验失败：渠道车辆记录不一致，请核对钢印后修改VIN重试", mismatch.getMessage());
        verify(auditService).recordIndependent(any(), eq(1L), isNull(), eq("VIN_VALIDATE_FAIL"), isNull(), isNull(),
            eq("FAILED"), isNull(), eq("FOAL_VEHICLE_VERIFICATION_FAILED"));
        verify(deliveryService, never()).confirmPickup(any(), any(), anyBoolean(), anyBoolean());

        StoreWorkbenchModels.DeliveryResponse result = service.confirmPickup("MS-1", request);
        assertSame(delivery, result);
        ArgumentCaptor<StoreWorkbenchModels.EvidenceRequest> evidenceCaptor =
            ArgumentCaptor.forClass(StoreWorkbenchModels.EvidenceRequest.class);
        verify(evidenceService).saveEvidence(eq("MS-1"), evidenceCaptor.capture(), eq(false));
        assertEquals(VIN, evidenceCaptor.getValue().getVin());
        assertEquals("Hermano", evidenceCaptor.getValue().getEmergencyContactRelationship());
        verify(orderMapper).update(isNull(), any());
        verify(foalAdapter, times(2)).validateVehicle("MS-1", VIN);
        verify(deliveryService).confirmPickup(eq("MS-1"), any(), eq(true), eq(true));
        verify(auditService).record(any(), eq(1L), eq("DEL-1"), eq("PICKUP_CONFIRM"), eq(1),
            eq(OrderStatusEnum.UNPAID.getCode()), eq("ACCEPTED"), isNull(), contains("vin=" + VIN));
    }

    @Test
    void internalChannelAcceptsFirstVinWithoutChannelValidationAndDuplicatesReturnExisting() {
        when(deliveryRequestMapper.selectOne(any())).thenReturn(null);
        when(evidenceMapper.findLatest(1L)).thenReturn(null);
        when(evidenceService.saveEvidence(eq("MS-1"), any(), eq(false)))
            .thenReturn(new StoreWorkbenchModels.EvidenceResponse());
        StoreWorkbenchModels.PrecheckResponse precheck = new StoreWorkbenchModels.PrecheckResponse();
        precheck.setCanDeliver(true);
        precheck.setEvidenceVersion(1);
        precheck.setConfirmationToken("token-1");
        when(evidenceService.precheck("MS-1")).thenReturn(precheck);
        StoreWorkbenchModels.DeliveryResponse delivery = new StoreWorkbenchModels.DeliveryResponse();
        delivery.setOrderNo("MS-1");
        delivery.setStatus("ACCEPTED");
        when(deliveryService.confirmPickup(eq("MS-1"), any(), eq(true), eq(true))).thenReturn(delivery);

        StoreWorkbenchModels.DeliveryResponse result = service.confirmPickup("MS-1", request("DEL-1", VIN, true, true));
        assertSame(delivery, result);
        verifyNoInteractions(foalAdapter);

        when(deliveryRequestMapper.selectOne(any())).thenReturn(new StoreDeliveryRequest());
        when(deliveryService.get("MS-1", "DEL-1")).thenReturn(delivery);
        assertSame(delivery, service.confirmPickup("MS-1", request("DEL-1", VIN, true, true)));
        verify(evidenceService, times(1)).saveEvidence(any(), any(), anyBoolean());
    }

    @Test
    void flowBoundOrderCannotUsePickupEndpointAndIncompletePrecheckBlocksDelivery() {
        order.setPurchaseProcessId(9L);
        ServiceException flow = assertThrows(ServiceException.class,
            () -> service.confirmPickup("MS-1", request("DEL-1", VIN, true, true)));
        assertEquals("流程订单请使用销售流程交付并等待客户确认", flow.getMessage());

        order.setPurchaseProcessId(null);
        when(deliveryRequestMapper.selectOne(any())).thenReturn(null);
        when(evidenceMapper.findLatest(1L)).thenReturn(null);
        when(evidenceService.saveEvidence(eq("MS-1"), any(), eq(false)))
            .thenReturn(new StoreWorkbenchModels.EvidenceResponse());
        StoreWorkbenchModels.PrecheckResponse blocked = new StoreWorkbenchModels.PrecheckResponse();
        blocked.setCanDeliver(false);
        blocked.setMissingItems(List.of("STAMP"));
        blocked.setBlockers(List.of());
        when(evidenceService.precheck("MS-1")).thenReturn(blocked);
        ServiceException missing = assertThrows(ServiceException.class,
            () -> service.confirmPickup("MS-1", request("DEL-1", VIN, true, true)));
        assertEquals("提车核销前置条件未满足:STAMP", missing.getMessage());
        verify(deliveryService, never()).confirmPickup(any(), any(), anyBoolean(), anyBoolean());
    }

    private StoreWorkbenchModels.PickupRequest request(String requestId, String vin,
                                                        boolean identity, boolean downPayment) {
        StoreWorkbenchModels.PickupRequest request = new StoreWorkbenchModels.PickupRequest();
        request.setDeliveryRequestId(requestId);
        request.setVin(vin);
        request.setIdentityConfirmed(identity);
        request.setDownPaymentConfirmed(downPayment);
        return request;
    }
}
