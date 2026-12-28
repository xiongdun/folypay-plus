package com.folypay.mall.integration.foal;

import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.service.FoalChannelRequestStore;
import com.folypay.mall.integration.foal.service.FoalChannelService;
import com.folypay.mall.integration.foal.service.FoalStoreChannelAdapter;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEmployeeMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.service.StoreChannelResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FoalStoreChannelAdapterTest {
    @Mock private FoalChannelService channelService;
    @Mock private FoalChannelRequestStore requestStore;
    @Mock private FoalExternalMappingMapper mappingMapper;
    @Mock private StoreEmployeeMapper employeeMapper;
    @Mock private MallOrderMapper orderMapper;
    @Mock private MallOrderItemMapper orderItemMapper;
    @Mock private StoreDeliveryRequestMapper deliveryMapper;
    @Mock private StoreEvidenceMapper evidenceMapper;

    private FoalStoreChannelAdapter adapter;
    private MallOrder order;

    @BeforeEach
    void setUp() {
        adapter = new FoalStoreChannelAdapter(channelService, requestStore, mappingMapper, employeeMapper,
            orderMapper, orderItemMapper, deliveryMapper, evidenceMapper, FoalTestSupport.jsonMapper());
        order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MS-1");
        order.setStoreId(2L);
        order.setEmployeeId(10L);
        order.setSource("STORE_ASSISTED");
        order.setContactName("");
        order.setContactPhone("+525512345678");
        order.setStoreRequestId("REQ-CREATE-1");
    }

    @Test
    void assistedCreateUsesOriginalRequestIdAndPhonePlaceholderInsteadOfFakeName() {
        when(orderMapper.selectOne(any())).thenReturn(order);
        MallOrderItem item = new MallOrderItem();
        item.setOrderId(1L);
        item.setGoodsId(201L);
        item.setQuantity(1);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(item));
        when(mappingMapper.selectOne(any())).thenReturn(
            mapping("PRODUCT", "SKU-1"), mapping("STORE", "STORE-1"), mapping("EMPLOYEE", "STAFF-1"));
        FoalModels.ChannelResult external = new FoalModels.ChannelResult("REQ-CREATE-1", "MS-1",
            "FOAL-ORDER-1", "SUCCESS", 0, false);
        when(channelService.createOrder(any())).thenReturn(external);

        StoreChannelResult result = adapter.createOrder("MS-1", "REQ-CREATE-1");

        ArgumentCaptor<FoalModels.CreateOrderCommand> captor =
            ArgumentCaptor.forClass(FoalModels.CreateOrderCommand.class);
        verify(channelService).createOrder(captor.capture());
        FoalModels.CreateOrderCommand command = captor.getValue();
        assertEquals("REQ-CREATE-1", command.requestId());
        assertEquals("MS-1", command.internalOrderNo());
        assertEquals("+525512345678", command.customerName());
        assertEquals("+525512345678", command.contactPhone());
        assertEquals("SUCCESS", result.getStatus());
        assertEquals("FOAL-ORDER-1", result.getExternalId());
    }

    @Test
    void validateVehicleRejectsWrongLocalVinAndDelegatesMatchedVinToChannel() {
        order.setVehicleVin("1HGCM82633A004352");
        when(orderMapper.selectOne(any())).thenReturn(order);

        assertFalse(adapter.validateVehicle("MS-1", "1HGCM82633A004353"));
        verifyNoInteractions(channelService);

        FoalModels.Vehicle vehicle = new FoalModels.Vehicle("1HGCM82633A004352", "SKU-1", "FOAL-ORDER-1");
        when(channelService.validateVehicle("MS-1", "1HGCM82633A004352")).thenReturn(vehicle);
        assertTrue(adapter.validateVehicle("MS-1", "1HGCM82633A004352"));
        verify(channelService).validateVehicle("MS-1", "1HGCM82633A004352");
    }

    private FoalExternalMapping mapping(String type, String externalId) {
        FoalExternalMapping mapping = new FoalExternalMapping();
        mapping.setMappingType(type);
        mapping.setExternalId(externalId);
        mapping.setInternalId("201");
        mapping.setOwnerSystem("NEW");
        return mapping;
    }
}
