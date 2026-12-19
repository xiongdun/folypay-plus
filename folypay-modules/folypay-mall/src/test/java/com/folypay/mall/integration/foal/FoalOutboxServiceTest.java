package com.folypay.mall.integration.foal;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalClientException;
import com.folypay.mall.integration.foal.domain.FoalOutboxEvent;
import com.folypay.mall.integration.foal.mapper.FoalOutboxEventMapper;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FoalOutboxServiceTest {

    private final FoalOutboxEventMapper mapper = mock(FoalOutboxEventMapper.class);
    private final FoalClient client = mock(FoalClient.class);
    private final AtomicReference<FoalOutboxEvent> saved = new AtomicReference<>();
    private FoalOutboxService service;

    @BeforeEach
    void setUp() {
        service = new FoalOutboxService(mapper, client, FoalTestSupport.jsonMapper(), FoalTestSupport.properties());
        when(mapper.selectOne(any())).thenAnswer(invocation -> saved.get());
        when(mapper.selectById(any())).thenAnswer(invocation -> saved.get());
        when(mapper.selectList(any())).thenAnswer(invocation -> {
            FoalOutboxEvent event = saved.get();
            return event != null && List.of("PENDING", "PROCESSING", "RETRY").contains(event.getStatus())
                ? List.of(event) : List.of();
        });
        when(mapper.insert(any(FoalOutboxEvent.class))).thenAnswer(invocation -> {
            FoalOutboxEvent event = invocation.getArgument(0);
            event.setOutboxId(1L);
            saved.set(event);
            return 1;
        });
        when(mapper.updateById(any(FoalOutboxEvent.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
    }

    @Test
    void failedDeliveryRetriesSamePersistentEventIdUntilSuccess() {
        FoalOutboxEvent event = service.enqueueVehicleDelivered("MALL-ORDER-1", "DELIVERY-1",
            Map.of("vin", "1M8GDM9AXKP042788", "deliveryRequestId", "DELIVERY-1"));
        assertThat(event.getEventId()).isEqualTo("FOAL:VEHICLE_DELIVERED:MALL-ORDER-1:DELIVERY-1");
        assertThat(event.getPayloadData()).contains("1M8GDM9AXKP042788");
        doThrow(new FoalClientException(FoalClientException.Category.TRANSPORT, "synthetic failure"))
            .doNothing().when(client).notify(any(), any(), any());

        assertThat(service.dispatch(10)).isZero();
        assertThat(saved.get().getStatus()).isEqualTo("RETRY");
        assertThat(saved.get().getRetryCount()).isEqualTo(1);
        assertThat(service.dispatch(10)).isEqualTo(1);
        assertThat(saved.get().getStatus()).isEqualTo("SUCCESS");
        assertThat(saved.get().getPublishedTime()).isNotNull();
        verify(client, times(2)).notify("VEHICLE_DELIVERED",
            "FOAL:VEHICLE_DELIVERED:MALL-ORDER-1:DELIVERY-1", event.getPayloadData() == null ? null :
                jsonTree(event.getPayloadData()));
        verify(mapper, times(1)).insert(any(FoalOutboxEvent.class));
    }

    @Test
    void duplicateEventIsIdempotentButSameIdCannotChangePayload() throws Exception {
        FoalOutboxEvent first = service.enqueueContractSigned("MALL-ORDER-1", "REQ-1", Map.of("status", "SIGNED"));
        FoalOutboxEvent duplicate = service.enqueueContractSigned("MALL-ORDER-1", "REQ-1", Map.of("status", "SIGNED"));
        assertThat(duplicate.getEventId()).isEqualTo(first.getEventId());
        verify(mapper, times(1)).insert(any(FoalOutboxEvent.class));
        assertThatThrownBy(() -> service.enqueueContractSigned("MALL-ORDER-1", "REQ-1", Map.of("status", "CHANGED")))
            .isInstanceOf(ServiceException.class);
        assertThat(FoalOutboxEvent.class.getDeclaredField("payloadData").getAnnotation(EncryptField.class)).isNotNull();
    }

    private static Object jsonTree(String json) {
        return FoalTestSupport.jsonMapper().readTree(json);
    }
}
