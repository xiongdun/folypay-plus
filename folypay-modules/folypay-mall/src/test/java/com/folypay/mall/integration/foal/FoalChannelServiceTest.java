package com.folypay.mall.integration.foal;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalClientException;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalChannelRequest;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.service.FoalChannelRequestStore;
import com.folypay.mall.integration.foal.service.FoalChannelService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FoalChannelServiceTest {

    private final FoalClient client = mock(FoalClient.class);
    private final FoalChannelRequestStore requestStore = mock(FoalChannelRequestStore.class);
    private final FoalExternalMappingMapper mappingMapper = mock(FoalExternalMappingMapper.class);
    private final Map<String, FoalChannelRequest> requests = new LinkedHashMap<>();
    private final AtomicReference<FoalExternalMapping> orderMapping = new AtomicReference<>();
    private FoalChannelService service;

    @BeforeEach
    void setUp() {
        FoalIntegrationProperties properties = FoalTestSupport.properties();
        service = new FoalChannelService(properties, client, requestStore, mappingMapper, FoalTestSupport.jsonMapper());
        when(requestStore.begin(anyString(), anyString(), anyString(), nullable(String.class), nullable(String.class),
            anyString(), anyString())).thenAnswer(invocation -> {
                String key = key(invocation.getArgument(0), invocation.getArgument(1));
                return requests.computeIfAbsent(key, ignored -> {
                    FoalChannelRequest request = new FoalChannelRequest();
                    request.setRequestPk((long) requests.size() + 1);
                    request.setOperation(invocation.getArgument(0));
                    request.setRequestId(invocation.getArgument(1));
                    request.setInternalOrderNo(invocation.getArgument(2));
                    request.setExternalOrderNo(invocation.getArgument(3));
                    request.setStoreNo(invocation.getArgument(4));
                    request.setRequestPayload(invocation.getArgument(5));
                    request.setPayloadHash(invocation.getArgument(6));
                    request.setStatus("PENDING");
                    request.setAttemptCount(0);
                    return request;
                });
            });
        when(requestStore.find(anyString(), anyString())).thenAnswer(invocation ->
            requests.get(key(invocation.getArgument(0), invocation.getArgument(1))));
        when(requestStore.findCreateByInternalOrder(anyString())).thenAnswer(invocation -> requests.values().stream()
            .filter(request -> "CREATE_ORDER".equals(request.getOperation())
                && request.getInternalOrderNo().equals(invocation.getArgument(0))).findFirst().orElse(null));
        when(requestStore.dispatched(anyLong())).thenAnswer(invocation -> {
            FoalChannelRequest request = byPk(invocation.getArgument(0));
            request.setAttemptCount(request.getAttemptCount() + 1);
            request.setStatus("PENDING");
            return request;
        });
        doAnswer(invocation -> {
            FoalChannelRequest request = byPk(invocation.getArgument(0));
            request.setExternalOrderNo(invocation.getArgument(1));
            request.setCustomerNo(invocation.getArgument(2));
            request.setChannelStatus(invocation.getArgument(3));
            request.setStatus("SUCCESS");
            request.setRecoveryStatus(Boolean.TRUE.equals(invocation.getArgument(5)) ? "RECOVERED" : "CONFIRMED");
            return null;
        }).when(requestStore).complete(anyLong(), anyString(), nullable(String.class), nullable(Integer.class),
            anyLong(), anyBoolean());
        doAnswer(invocation -> {
            FoalChannelRequest request = byPk(invocation.getArgument(0));
            String category = invocation.getArgument(1);
            request.setStatus(List.of("TIMEOUT", "TRANSPORT", "INVALID_RESPONSE", "DELIVERY_PENDING",
                "QUERY_PENDING").contains(category)
                ? "PENDING" : "REJECTED");
            request.setErrorCategory(category);
            return null;
        }).when(requestStore).failed(anyLong(), anyString(), anyLong());
        when(requestStore.pending(anyInt())).thenAnswer(invocation -> requests.values().stream()
            .filter(request -> "PENDING".equals(request.getStatus())).toList());
        when(requestStore.successfulCreates(anyInt(), anyLong())).thenAnswer(invocation -> requests.values().stream()
            .filter(request -> "CREATE_ORDER".equals(request.getOperation())
                && "SUCCESS".equals(request.getStatus())
                && request.getRequestPk() > invocation.getArgument(1, Long.class)).toList());
        when(mappingMapper.selectOne(any())).thenAnswer(invocation -> orderMapping.get());
        when(mappingMapper.insert(any(FoalExternalMapping.class))).thenAnswer(invocation -> {
            FoalExternalMapping mapping = invocation.getArgument(0);
            mapping.setMappingId(1L);
            orderMapping.set(mapping);
            return 1;
        });
    }

    @Test
    void createTimeoutQueriesOriginalRequestAndNeverCreatesSecondOrder() {
        FoalModels.CreateOrderCommand command = FoalTestSupport.createCommand();
        when(client.createOrder(command)).thenThrow(new FoalClientException(
            FoalClientException.Category.TIMEOUT, "timeout"));
        when(client.queryOrder(isNull(), eq(command.requestId()))).thenReturn(FoalTestSupport.externalOrder(command.requestId(), 0));

        FoalModels.ChannelResult result = service.createOrder(command);
        assertThat(result.status()).isEqualTo("SUCCESS");
        assertThat(result.externalOrderNo()).isEqualTo("FOAL-ORDER-1");
        assertThat(result.recovered()).isTrue();
        verify(client, times(1)).createOrder(command);
        verify(client, times(1)).queryOrder(null, command.requestId());

        service.createOrder(command);
        verify(client, times(1)).createOrder(command);
        verifyNoMoreInteractions(client);
    }

    @Test
    void createResponseWithoutMatchingRequestIdIsNeverRecordedAsSuccess() {
        FoalModels.CreateOrderCommand command = FoalTestSupport.createCommand();
        when(client.createOrder(command)).thenReturn(new FoalModels.Order("FOAL-ORDER-1", null,
            "CUSTOMER-1", 0, null, null));
        assertThatThrownBy(() -> service.createOrder(command))
            .isInstanceOf(ServiceException.class).hasMessageContaining("请求号");
        verify(requestStore, never()).complete(anyLong(), anyString(), any(), any(), anyLong(), anyBoolean());
        assertThat(requests.values()).singleElement().extracting(FoalChannelRequest::getStatus).isEqualTo("PENDING");
    }

    @Test
    void externalSuccessWithLocalMappingFailureIsCompensatedWithoutAnotherExternalCall() {
        FoalModels.CreateOrderCommand command = FoalTestSupport.createCommand();
        when(client.createOrder(command)).thenReturn(FoalTestSupport.externalOrder(command.requestId(), 0));
        doThrow(new ServiceException("synthetic local mapping failure")).when(mappingMapper).insert(any(FoalExternalMapping.class));

        assertThatThrownBy(() -> service.createOrder(command)).isInstanceOf(ServiceException.class);
        FoalChannelRequest saved = requests.get(key("CREATE_ORDER", command.requestId()));
        assertThat(saved.getStatus()).isEqualTo("SUCCESS");
        assertThat(saved.getExternalOrderNo()).isEqualTo("FOAL-ORDER-1");
        verify(client, never()).queryOrder(any(), any());

        reset(mappingMapper);
        when(mappingMapper.selectOne(any())).thenReturn(null);
        when(mappingMapper.insert(any(FoalExternalMapping.class))).thenAnswer(invocation -> {
            orderMapping.set(invocation.getArgument(0));
            return 1;
        });
        service.recoverPending(10);
        assertThat(orderMapping.get().getInternalId()).isEqualTo(command.internalOrderNo());
        verify(client, times(1)).createOrder(command);
        verify(client, never()).queryOrder(any(), any());
    }

    @Test
    void localResultFailureLeavesPendingFactForOriginalRequestRecovery() {
        FoalModels.CreateOrderCommand command = FoalTestSupport.createCommand();
        when(client.createOrder(command)).thenReturn(FoalTestSupport.externalOrder(command.requestId(), 0));
        when(client.queryOrder(null, command.requestId())).thenReturn(FoalTestSupport.externalOrder(command.requestId(), 0));
        doThrow(new ServiceException("synthetic local result failure"))
            .doAnswer(invocation -> {
                FoalChannelRequest request = byPk(invocation.getArgument(0));
                request.setExternalOrderNo(invocation.getArgument(1));
                request.setChannelStatus(invocation.getArgument(3));
                request.setStatus("SUCCESS");
                return null;
            }).when(requestStore).complete(anyLong(), anyString(), nullable(String.class), nullable(Integer.class),
                anyLong(), anyBoolean());

        assertThatThrownBy(() -> service.createOrder(command)).isInstanceOf(ServiceException.class);
        assertThat(requests.get(key("CREATE_ORDER", command.requestId())).getStatus()).isEqualTo("PENDING");
        FoalModels.ChannelResult recovered = service.createOrder(command);
        assertThat(recovered.status()).isEqualTo("SUCCESS");
        verify(client, times(1)).createOrder(command);
        verify(client, times(1)).queryOrder(null, command.requestId());
    }

    @Test
    void deliveryTimeoutRecoversByQueryAndRepeatDoesNotDeliverAgain() {
        seedCreatedOrder();
        FoalModels.DeliveryCommand command = deliveryCommand();
        when(client.deliver(command)).thenThrow(new FoalClientException(FoalClientException.Category.TIMEOUT, "timeout"));
        when(client.queryOrder("FOAL-ORDER-1", "DELIVERY-1"))
            .thenReturn(FoalTestSupport.externalOrder("DELIVERY-1", 40));

        FoalModels.ChannelResult result = service.deliver(command);
        assertThat(result.status()).isEqualTo("SUCCESS");
        service.deliver(command);
        verify(client, times(1)).deliver(command);
        verify(client, times(1)).queryOrder("FOAL-ORDER-1", "DELIVERY-1");
    }

    @Test
    void acceptedButNotDeliveredResponseStaysPendingUntilOriginalRequestQueryConfirms() {
        seedCreatedOrder();
        FoalModels.DeliveryCommand command = deliveryCommand();
        when(client.deliver(command)).thenReturn(new FoalModels.Order("FOAL-ORDER-1", "DELIVERY-1",
            "CUSTOMER-1", 10, "1M8GDM9AXKP042788", null));
        when(client.queryOrder("FOAL-ORDER-1", "DELIVERY-1"))
            .thenReturn(FoalTestSupport.externalOrder("DELIVERY-1", 40));

        assertThat(service.deliver(command).status()).isEqualTo("PENDING");
        assertThat(service.deliver(command).status()).isEqualTo("SUCCESS");
        verify(client, times(1)).deliver(command);
        verify(client, times(1)).queryOrder("FOAL-ORDER-1", "DELIVERY-1");
    }

    @Test
    void deliveryResponseFromAnotherOrderOrWithWrongVinNeverCompletes() {
        seedCreatedOrder();
        FoalModels.DeliveryCommand command = deliveryCommand();
        when(client.deliver(command)).thenReturn(new FoalModels.Order("OTHER-ORDER", "DELIVERY-1",
            "CUSTOMER-1", 40, "1M8GDM9AXKP042788", null));
        assertThatThrownBy(() -> service.deliver(command))
            .isInstanceOf(ServiceException.class).hasMessageContaining("外部订单归属");
        verify(requestStore, never()).complete(anyLong(), anyString(), any(), any(), anyLong(), anyBoolean());

        requests.clear();
        seedCreatedOrder();
        when(client.deliver(command)).thenReturn(new FoalModels.Order("FOAL-ORDER-1", "DELIVERY-1",
            "CUSTOMER-1", 40, "1HGCM82633A004352", null));
        assertThatThrownBy(() -> service.deliver(command))
            .isInstanceOf(ServiceException.class).hasMessageContaining("VIN");
        verify(requestStore, never()).complete(anyLong(), anyString(), any(), any(), anyLong(), anyBoolean());
    }

    @Test
    void preparedOrderIsDurableBeforeCommitAndRecoveryDispatchesItOnce() {
        FoalModels.CreateOrderCommand command = FoalTestSupport.createCommand();
        when(client.createOrder(command)).thenReturn(FoalTestSupport.externalOrder(command.requestId(), 0));
        assertThat(service.enqueueOrder(command).status()).isEqualTo("PENDING");
        verifyNoInteractions(client);
        assertThat(service.recoverPending(10)).isEqualTo(1);
        verify(client, times(1)).createOrder(command);
        assertThat(requests.values()).singleElement().extracting(FoalChannelRequest::getStatus)
            .isEqualTo("SUCCESS");
    }

    @Test
    void vinOrOrderOwnershipMismatchIsRejectedWithoutMutation() {
        seedCreatedOrder();
        when(client.vehicle("1M8GDM9AXKP042788")).thenReturn(new FoalModels.Vehicle(
            "1M8GDM9AXKP042788", "SKU-1", "ANOTHER-ORDER"));
        assertThatThrownBy(() -> service.validateVehicle("MALL-ORDER-1", "1M8GDM9AXKP042788"))
            .isInstanceOf(ServiceException.class)
            .hasMessageContaining("不匹配");
        assertThat(requests).hasSize(1);
    }

    private void seedCreatedOrder() {
        FoalChannelRequest create = new FoalChannelRequest();
        create.setRequestPk(99L);
        create.setOperation("CREATE_ORDER");
        create.setRequestId("REQ-CREATE-1");
        create.setInternalOrderNo("MALL-ORDER-1");
        create.setExternalOrderNo("FOAL-ORDER-1");
        create.setStatus("SUCCESS");
        create.setAttemptCount(1);
        create.setRequestPayload(FoalTestSupport.jsonMapper().writeValueAsString(FoalTestSupport.createCommand()));
        requests.put(key("CREATE_ORDER", create.getRequestId()), create);
        FoalExternalMapping mapping = new FoalExternalMapping();
        mapping.setMappingType("ORDER");
        mapping.setExternalId("FOAL-ORDER-1");
        mapping.setInternalId("MALL-ORDER-1");
        mapping.setOwnerSystem("NEW");
        orderMapping.set(mapping);
    }

    private static FoalModels.DeliveryCommand deliveryCommand() {
        return new FoalModels.DeliveryCommand("DELIVERY-1", "MALL-ORDER-1", "FOAL-ORDER-1",
            "STAFF-1", "Synthetic", null, null,
            List.of(new FoalModels.DeliveryItem("1M8GDM9AXKP042788", List.of())));
    }

    private FoalChannelRequest byPk(Long id) {
        return requests.values().stream().filter(request -> id.equals(request.getRequestPk())).findFirst().orElseThrow();
    }

    private static String key(String operation, String requestId) {
        return operation + ":" + requestId;
    }
}
