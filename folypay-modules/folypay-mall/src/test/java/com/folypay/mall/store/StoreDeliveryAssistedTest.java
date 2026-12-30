package com.folypay.mall.store;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.domain.StoreOutbox;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.mapper.StoreOutboxMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreAuditService;
import com.folypay.mall.store.service.StoreChannelAdapter;
import com.folypay.mall.store.service.StoreChannelResult;
import com.folypay.mall.store.service.StoreDeliveryService;
import com.folypay.mall.store.service.StoreEvidenceService;
import com.folypay.mall.store.service.StoreOrderService;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import com.folypay.mall.store.service.StoreWorkbenchProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreDeliveryAssistedTest {
    @Mock private StoreAccessService accessService;
    @Mock private StoreOrderService orderService;
    @Mock private StoreEvidenceService evidenceService;
    @Mock private StoreEvidenceMapper evidenceMapper;
    @Mock private StoreDeliveryRequestMapper deliveryMapper;
    @Mock private StoreOutboxMapper outboxMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private IMallOrderService mallOrderService;
    @Mock private StoreAuditService auditService;
    @Mock private StoreChannelAdapter foalAdapter;
    @Mock private FoalOutboxService foalOutboxService;

    private StoreWorkbenchProperties properties;
    private StoreDeliveryService service;
    private MallOrder order;
    private StoreEvidence evidence;

    @org.junit.jupiter.api.BeforeAll
    static void initJsonContext() {
        new cn.hutool.extra.spring.SpringUtil().setApplicationContext(new org.springframework.context.support.GenericApplicationContext() {{
            registerBean(tools.jackson.databind.json.JsonMapper.class, () -> tools.jackson.databind.json.JsonMapper.builder().build());
            refresh();
        }});
    }

    @BeforeEach
    void setUp() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
            MallOrder.class);
        properties = new StoreWorkbenchProperties();
        service = new StoreDeliveryService(accessService, orderService, evidenceService, evidenceMapper,
            deliveryMapper, outboxMapper, orderMapper, mallOrderService, auditService, List.of(foalAdapter),
            foalOutboxService, properties);
        when(accessService.require("store:delivery:create"))
            .thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MS-1");
        order.setStoreId(2L);
        order.setSource("STORE_ASSISTED");
        order.setStatus(OrderStatusEnum.UNPAID.getCode());
        order.setPayType(PayTypeEnum.FULL.getCode());
        order.setContactName("Ana");
        order.setContactPhone("+525512345678");
        order.setVehicleVin("1HGCM82633A004352");
        when(orderService.requireOrder("MS-1", 2L)).thenReturn(order);
        evidence = new StoreEvidence();
        evidence.setEvidenceId(9L);
        evidence.setOrderId(1L);
        evidence.setVersion(1);
        evidence.setStatus("DRAFT");
        evidence.setVin("1HGCM82633A004352");
        evidence.setConfirmationTokenHash(DigestUtil.sha256Hex("token-1"));
        lenient().when(evidenceService.requireVersion(1L, 1)).thenReturn(evidence);
        lenient().when(evidenceMapper.findLatest(1L)).thenReturn(evidence);
        AtomicReference<StoreDeliveryRequest> saved = new AtomicReference<>();
        lenient().when(deliveryMapper.selectOne(any())).thenAnswer(invocation -> saved.get());
        lenient().when(deliveryMapper.insert(any(StoreDeliveryRequest.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        lenient().when(orderMapper.update(isNull(), any())).thenReturn(1);
        lenient().when(outboxMapper.insert(any(StoreOutbox.class))).thenReturn(1);
    }

    @Test
    void fullAssistedInternalChannelCompletesOrderWithoutCreditDeliverCall() {
        MallOrder completed = new MallOrder();
        completed.setOrderId(1L);
        completed.setOrderNo("MS-1");
        completed.setStoreId(2L);
        completed.setSource("STORE_ASSISTED");
        completed.setPayType(PayTypeEnum.FULL.getCode());
        completed.setStatus(OrderStatusEnum.COMPLETED.getCode());
        completed.setVehicleVin(evidence.getVin());
        when(orderMapper.selectById(1L)).thenReturn(order, completed);

        StoreWorkbenchModels.DeliveryResponse response = service.confirmPickup("MS-1", command(), true, true);

        assertEquals("DR-1", response.getDeliveryRequestId());
        assertTrue(java.util.Set.of("ACCEPTED", "SUCCESS").contains(response.getStatus()));
        verify(evidenceService).assertDeliverable(order, evidence);
        verify(deliveryMapper).insert(any(StoreDeliveryRequest.class));
        verify(outboxMapper).insert(any(StoreOutbox.class));
        verify(mallOrderService, never()).deliver(anyLong());
        verifyNoInteractions(foalAdapter);
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<MallOrder>> captor =
            ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(orderMapper, times(2)).update(isNull(), captor.capture());
        assertTrue(captor.getAllValues().getLast().getParamNameValuePairs().values()
            .contains(OrderStatusEnum.COMPLETED.getCode()));
        assertEquals("SUCCESS", deliveryStatus(savedDelivery()));
    }

    @Test
    void installmentAssistedInternalChannelTriggersExistingLoanDeliveryPath() {
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        order.setDownPayment(new java.math.BigDecimal("2000"));
        order.setCreditContractNo("CC1");
        MallOrder disbursing = new MallOrder();
        disbursing.setOrderId(1L);
        disbursing.setOrderNo("MS-1");
        disbursing.setStoreId(2L);
        disbursing.setSource("STORE_ASSISTED");
        disbursing.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        disbursing.setStatus(OrderStatusEnum.DISBURSING.getCode());
        disbursing.setVehicleVin(evidence.getVin());
        when(orderMapper.selectById(1L)).thenReturn(order, order, disbursing);
        when(mallOrderService.deliver(1L)).thenReturn(true);

        StoreWorkbenchModels.DeliveryResponse response = service.confirmPickup("MS-1", command(), true, true);

        assertEquals("DR-1", response.getDeliveryRequestId());
        verify(mallOrderService).deliver(1L);
        verify(mallOrderService, never()).reconcileLoan(anyLong());
        verifyNoInteractions(foalAdapter);
        assertEquals("PROCESSING", deliveryStatus(savedDelivery()));
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<MallOrder>> captor =
            ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(orderMapper, times(1)).update(isNull(), captor.capture());
        assertNotNull(captor.getValue());
    }

    @Test
    void assistedOrderUnderFoalChannelPreparesAndConfirmsDeliveryThroughAdapter() {
        properties.setEmployeeChannel("FOAL");
        MallOrder completed = new MallOrder();
        completed.setOrderId(1L);
        completed.setOrderNo("MS-1");
        completed.setStoreId(2L);
        completed.setSource("STORE_ASSISTED");
        completed.setPayType(PayTypeEnum.FULL.getCode());
        completed.setStatus(OrderStatusEnum.COMPLETED.getCode());
        completed.setVehicleVin(evidence.getVin());
        when(orderMapper.selectById(1L)).thenReturn(order, completed);
        when(foalAdapter.channel()).thenReturn("FOAL");
        StoreChannelResult confirmed = new StoreChannelResult();
        confirmed.setStatus("SUCCESS");
        when(foalAdapter.confirmDelivery("MS-1", "DR-1")).thenReturn(confirmed);

        service.confirmPickup("MS-1", command(), true, true);

        verify(foalAdapter).prepareDelivery("MS-1", "DR-1");
        verify(foalAdapter).confirmDelivery("MS-1", "DR-1");
        verify(foalOutboxService).enqueueVehicleDelivered(eq("MS-1"), eq("DR-1"), any());
        verify(mallOrderService, never()).deliver(anyLong());
    }

    @Test
    void legacyDeliveryRejectsAssistedOrderBeforeEvidenceOrChannelSideEffects() {
        ServiceException error = assertThrows(ServiceException.class,
            () -> service.confirm("MS-1", command()));

        assertEquals("代客订单请通过提车核销确认交付", error.getMessage());
        verifyNoInteractions(evidenceService, deliveryMapper, outboxMapper, foalAdapter, foalOutboxService);
        verify(orderMapper, never()).update(isNull(), any());
    }

    @Test
    void pickupConfirmationRequiresIdentityAndDownPaymentConfirmationsBeforeSideEffects() {
        ServiceException identity = assertThrows(ServiceException.class,
            () -> service.confirmPickup("MS-1", command(), false, true));
        assertEquals("请先勾选已核对客户身份和已收到首付款", identity.getMessage());

        ServiceException downPayment = assertThrows(ServiceException.class,
            () -> service.confirmPickup("MS-1", command(), true, false));
        assertEquals("请先勾选已核对客户身份和已收到首付款", downPayment.getMessage());
        verifyNoInteractions(evidenceService, deliveryMapper, outboxMapper, foalAdapter, foalOutboxService);
        verify(orderMapper, never()).update(isNull(), any());
    }

    private StoreDeliveryRequest savedDelivery() {
        ArgumentCaptor<StoreDeliveryRequest> captor = ArgumentCaptor.forClass(StoreDeliveryRequest.class);
        verify(deliveryMapper).insert(captor.capture());
        return captor.getValue();
    }

    private String deliveryStatus(StoreDeliveryRequest inserted) {
        return inserted.getCurrentStatus();
    }

    private StoreWorkbenchModels.DeliveryCommand command() {
        StoreWorkbenchModels.DeliveryCommand command = new StoreWorkbenchModels.DeliveryCommand();
        command.setDeliveryRequestId("DR-1");
        command.setEvidenceVersion(1);
        command.setConfirmationToken("token-1");
        return command;
    }
}
