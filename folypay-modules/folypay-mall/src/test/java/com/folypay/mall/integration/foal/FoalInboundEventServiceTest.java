package com.folypay.mall.integration.foal;

import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.client.FoalSignatures;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.controller.FoalCallbackException;
import com.folypay.mall.integration.foal.domain.FoalChannelRequest;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.domain.FoalInboundEvent;
import com.folypay.mall.integration.foal.mapper.FoalChannelRequestMapper;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.mapper.FoalInboundEventMapper;
import com.folypay.mall.integration.foal.service.FoalDeliveryFactHandler;
import com.folypay.mall.integration.foal.service.FoalInboundEventService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FoalInboundEventServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-19T00:00:00Z"), ZoneOffset.UTC);
    private final FoalInboundEventMapper eventMapper = mock(FoalInboundEventMapper.class);
    private final FoalExternalMappingMapper mappingMapper = mock(FoalExternalMappingMapper.class);
    private final FoalChannelRequestMapper requestMapper = mock(FoalChannelRequestMapper.class);
    private final FoalDeliveryFactHandler handler = mock(FoalDeliveryFactHandler.class);
    private final AtomicReference<FoalInboundEvent> saved = new AtomicReference<>();
    private FoalIntegrationProperties properties;
    private FoalInboundEventService service;
    private FoalExternalMapping mapping;

    @BeforeEach
    void setUp() {
        properties = FoalTestSupport.properties();
        service = new FoalInboundEventService(properties, eventMapper, mappingMapper, requestMapper,
            handler, FoalTestSupport.jsonMapper(), CLOCK);
        mapping = mapping("NEW");
        when(mappingMapper.selectOne(any())).thenAnswer(invocation -> mapping);
        FoalChannelRequest delivery = new FoalChannelRequest();
        delivery.setRequestPk(1L);
        delivery.setOperation("DELIVERY");
        delivery.setRequestId("DELIVERY-1");
        delivery.setInternalOrderNo("MALL-ORDER-1");
        delivery.setExternalOrderNo("FOAL-ORDER-1");
        when(requestMapper.selectOne(any())).thenReturn(delivery);
        when(eventMapper.selectOne(any())).thenAnswer(invocation -> saved.get());
        when(eventMapper.insert(any(FoalInboundEvent.class))).thenAnswer(invocation -> {
            FoalInboundEvent event = invocation.getArgument(0);
            event.setEventPk(1L);
            saved.set(event);
            return 1;
        });
        when(eventMapper.updateById(any(FoalInboundEvent.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        when(requestMapper.updateById(any(FoalChannelRequest.class))).thenReturn(1);
    }

    @Test
    void validNewEventPersistsBeforeAdvancingAndDuplicateHasNoSecondSideEffect() {
        String body = body("EVT-1", CLOCK.millis() - 1000);
        FoalModels.InboundEvent result = receive(body, "nonce-1", signature(body, "nonce-1"));
        assertThat(result.status()).isEqualTo("SUCCESS");
        assertThat(saved.get().getPayloadHash()).isEqualTo(FoalSignatures.sha256(body));
        verify(handler).confirmExternalDelivery("MALL-ORDER-1", "DELIVERY-1", "EVT-1", "1M8GDM9AXKP042788");

        FoalModels.InboundEvent duplicate = receive(body, "nonce-1", signature(body, "nonce-1"));
        assertThat(duplicate.status()).isEqualTo("DUPLICATE");
        verify(handler, times(1)).confirmExternalDelivery(any(), any(), any(), any());
    }

    @Test
    void staleLateEventKeepsNewerMappingState() {
        mapping.setLastEventTime(LocalDateTime.ofInstant(CLOCK.instant().plusSeconds(60), ZoneOffset.UTC));
        String body = body("EVT-OLD", CLOCK.millis() - 1000);
        FoalModels.InboundEvent result = receive(body, "nonce-old", signature(body, "nonce-old"));
        assertThat(result.status()).isEqualTo("IGNORED_STALE");
        verifyNoInteractions(handler);
        verify(mappingMapper, never()).updateById(any(FoalExternalMapping.class));
    }

    @Test
    void legacyAndUnknownOwnershipNeverAdvanceLocalDelivery() {
        mapping = mapping("LEGACY");
        String legacyBody = body("EVT-LEGACY", CLOCK.millis());
        assertThat(receive(legacyBody, "nonce-legacy", signature(legacyBody, "nonce-legacy")).status())
            .isEqualTo("ROUTED_LEGACY");

        saved.set(null);
        mapping = null;
        String unknownBody = body("EVT-UNKNOWN", CLOCK.millis());
        assertThat(receive(unknownBody, "nonce-unknown", signature(unknownBody, "nonce-unknown")).status())
            .isEqualTo("EXCEPTION");
        assertThat(saved.get().getErrorReason()).isEqualTo("ORDER_OWNERSHIP_UNKNOWN");
        verifyNoInteractions(handler);
    }

    @Test
    void anonymousInvalidSignatureExpiredTimestampAndNonceReplayAreRejected() {
        String body = body("EVT-AUTH", CLOCK.millis());
        assertThatThrownBy(() -> service.receive(null, null, null, null, null, body, false, null))
            .isInstanceOfSatisfying(FoalCallbackException.class, exception -> {
                assertThat(exception.getHttpStatus()).isEqualTo(401);
                assertThat(exception.getCode()).isEqualTo("AUTH_REQUIRED");
            });
        assertThatThrownBy(() -> receive(body, "nonce-auth", "bad-signature"))
            .isInstanceOfSatisfying(FoalCallbackException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("SIGNATURE_INVALID"));
        String timestamp = String.valueOf(CLOCK.millis() - 600_000);
        String signature = FoalSignatures.inbound("FOAL", properties.getCallback().getApiKey(), timestamp,
            "nonce-expired", body, properties.getCallback().getSignSecret());
        assertThatThrownBy(() -> service.receive("FOAL", properties.getCallback().getApiKey(), timestamp,
            "nonce-expired", signature, body, false, null))
            .isInstanceOfSatisfying(FoalCallbackException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("TIMESTAMP_EXPIRED"));

        when(eventMapper.insert(any(FoalInboundEvent.class))).thenThrow(new DuplicateKeyException("synthetic nonce unique"));
        assertThatThrownBy(() -> receive(body, "nonce-replay", signature(body, "nonce-replay")))
            .isInstanceOfSatisfying(FoalCallbackException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("NONCE_REPLAY"));
        verifyNoInteractions(handler);
    }

    @Test
    void productionRequiresHttpsAtGatewayBoundary() {
        properties.setEnvironment("production");
        String body = body("EVT-HTTPS", CLOCK.millis());
        assertThatThrownBy(() -> receive(body, "nonce-https", signature(body, "nonce-https")))
            .isInstanceOfSatisfying(FoalCallbackException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("HTTPS_REQUIRED"));
        FoalModels.InboundEvent accepted = service.receive("FOAL", properties.getCallback().getApiKey(),
            String.valueOf(CLOCK.millis()), "nonce-https", signature(body, "nonce-https"), body,
            false, "https");
        assertThat(accepted.status()).isEqualTo("SUCCESS");
    }

    @Test
    void eventTimestampOutsideReplayWindowCannotBlockFutureEvents() {
        String body = body("EVT-FUTURE", CLOCK.millis() + 600_000);
        assertThatThrownBy(() -> receive(body, "nonce-future", signature(body, "nonce-future")))
            .isInstanceOfSatisfying(FoalCallbackException.class, exception -> {
                assertThat(exception.getHttpStatus()).isEqualTo(400);
                assertThat(exception.getCode()).isEqualTo("EVENT_TIMESTAMP_INVALID");
            });
        verifyNoInteractions(handler);
    }

    private FoalModels.InboundEvent receive(String body, String nonce, String signature) {
        return service.receive("FOAL", properties.getCallback().getApiKey(), String.valueOf(CLOCK.millis()),
            nonce, signature, body, false, null);
    }

    private String signature(String body, String nonce) {
        return FoalSignatures.inbound("FOAL", properties.getCallback().getApiKey(),
            String.valueOf(CLOCK.millis()), nonce, body, properties.getCallback().getSignSecret());
    }

    private static String body(String eventId, long eventTimestamp) {
        return "{\"eventType\":\"car.delivered\",\"eventId\":\"" + eventId + "\","
            + "\"timestamp\":" + eventTimestamp + ",\"data\":{\"orderNo\":\"FOAL-ORDER-1\","
            + "\"carVin\":\"1M8GDM9AXKP042788\"}}";
    }

    private static FoalExternalMapping mapping(String owner) {
        FoalExternalMapping mapping = new FoalExternalMapping();
        mapping.setMappingId(1L);
        mapping.setMappingType("ORDER");
        mapping.setExternalId("FOAL-ORDER-1");
        mapping.setInternalId("MALL-ORDER-1");
        mapping.setOwnerSystem(owner);
        return mapping;
    }
}
