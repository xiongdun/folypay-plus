package com.folypay.mall.integration.foal.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

/** FOAL 入站事件验签、防重、归属分流与幂等推进。 */
@Service
public class FoalInboundEventService {

    private final FoalIntegrationProperties properties;
    private final FoalInboundEventMapper eventMapper;
    private final FoalExternalMappingMapper mappingMapper;
    private final FoalChannelRequestMapper requestMapper;
    private final FoalDeliveryFactHandler deliveryFactHandler;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    @Autowired
    public FoalInboundEventService(FoalIntegrationProperties properties, FoalInboundEventMapper eventMapper,
                                   FoalExternalMappingMapper mappingMapper, FoalChannelRequestMapper requestMapper,
                                   FoalDeliveryFactHandler deliveryFactHandler, JsonMapper jsonMapper) {
        this(properties, eventMapper, mappingMapper, requestMapper, deliveryFactHandler, jsonMapper, Clock.systemUTC());
    }

    public FoalInboundEventService(FoalIntegrationProperties properties, FoalInboundEventMapper eventMapper,
                                   FoalExternalMappingMapper mappingMapper, FoalChannelRequestMapper requestMapper,
                                   FoalDeliveryFactHandler deliveryFactHandler, JsonMapper jsonMapper, Clock clock) {
        this.properties = properties;
        this.eventMapper = eventMapper;
        this.mappingMapper = mappingMapper;
        this.requestMapper = requestMapper;
        this.deliveryFactHandler = deliveryFactHandler;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Transactional(rollbackFor = Exception.class)
    public FoalModels.InboundEvent receive(String channelCode, String apiKey, String timestamp,
                                           String nonce, String signature, String rawBody,
                                           boolean secure, String forwardedProto) {
        verifyTransport(secure, forwardedProto);
        verifyHeaders(channelCode, apiKey, timestamp, nonce, signature, rawBody);
        if (rawBody == null || rawBody.length() > 1_000_000) {
            throw new FoalCallbackException(400, "BODY_INVALID", "event body invalid");
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(rawBody);
        } catch (RuntimeException exception) {
            throw new FoalCallbackException(400, "BODY_INVALID", "event body invalid");
        }
        String eventId = text(root, "eventId");
        String eventType = text(root, "eventType");
        JsonNode data = root == null ? null : root.get("data");
        String orderNo = text(data, "orderNo", "channelOrderNo");
        if (!StringUtils.hasText(eventId) || !StringUtils.hasText(eventType)
            || !StringUtils.hasText(orderNo) || root == null || root.get("timestamp") == null) {
            throw new FoalCallbackException(400, "EVENT_INVALID", "event fields missing");
        }
        JsonNode timestampNode = root.get("timestamp");
        if (!timestampNode.isNumber()) {
            throw new FoalCallbackException(400, "EVENT_INVALID", "event timestamp invalid");
        }
        long eventTimestamp = timestampNode.asLong();
        long nowMillis = clock.millis();
        long callbackWindow = properties.getCallback().getTimestampWindow().toMillis();
        if (eventTimestamp < nowMillis - callbackWindow || eventTimestamp > nowMillis + callbackWindow) {
            throw new FoalCallbackException(400, "EVENT_TIMESTAMP_INVALID", "event timestamp outside window");
        }
        String payloadHash = FoalSignatures.sha256(rawBody);
        FoalInboundEvent existing = event(eventId);
        if (existing != null) {
            if (!payloadHash.equals(existing.getPayloadHash())) {
                throw new FoalCallbackException(409, "EVENT_CONFLICT", "event id reused");
            }
            if ("RECEIVED".equals(existing.getStatus())
                || ("EXCEPTION".equals(existing.getStatus()) && "NEW".equals(existing.getOwnerSystem()))) {
                return process(existing);
            }
            return model(existing, "DUPLICATE");
        }

        FoalInboundEvent event = new FoalInboundEvent();
        event.setEventId(eventId);
        event.setNonce(nonce);
        event.setChannelCode(channelCode);
        event.setEventType(eventType);
        event.setEventTimestamp(eventTimestamp);
        event.setReceivedTime(LocalDateTime.now(clock));
        event.setOrderNo(orderNo);
        event.setVin(text(data, "vin", "carVin"));
        event.setOwnerSystem("UNKNOWN");
        event.setStatus("RECEIVED");
        event.setPayloadData(rawBody);
        event.setPayloadHash(payloadHash);
        event.setVersion(0);
        try {
            eventMapper.insert(event);
        } catch (DuplicateKeyException exception) {
            FoalInboundEvent duplicateEvent = event(eventId);
            if (duplicateEvent != null && payloadHash.equals(duplicateEvent.getPayloadHash())) {
                return model(duplicateEvent, "DUPLICATE");
            }
            throw new FoalCallbackException(409, "NONCE_REPLAY", "nonce replayed");
        }
        return process(event);
    }

    private FoalModels.InboundEvent process(FoalInboundEvent event) {
        FoalExternalMapping mapping = mappingMapper.selectOne(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, "ORDER")
            .eq(FoalExternalMapping::getExternalId, event.getOrderNo())
            .last("limit 1"));
        if (mapping == null) {
            event.setOwnerSystem("UNKNOWN");
            event.setStatus("EXCEPTION");
            event.setErrorReason("ORDER_OWNERSHIP_UNKNOWN");
            eventMapper.updateById(event);
            return model(event, null);
        }
        event.setOwnerSystem(mapping.getOwnerSystem());
        if ("LEGACY".equals(mapping.getOwnerSystem())) {
            event.setStatus("ROUTED_LEGACY");
            eventMapper.updateById(event);
            return model(event, null);
        }
        if (!"NEW".equals(mapping.getOwnerSystem()) || !StringUtils.hasText(mapping.getInternalId())) {
            event.setStatus("EXCEPTION");
            event.setErrorReason("ORDER_OWNERSHIP_INVALID");
            eventMapper.updateById(event);
            return model(event, null);
        }
        LocalDateTime eventTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.getEventTimestamp()), ZoneOffset.UTC);
        if (mapping.getLastEventTime() != null && !eventTime.isAfter(mapping.getLastEventTime())) {
            event.setStatus("IGNORED_STALE");
            eventMapper.updateById(event);
            return model(event, null);
        }
        if (!"car.delivered".equals(event.getEventType()) && !"vehicle.delivered".equals(event.getEventType())) {
            event.setStatus("RECORDED_UNSUPPORTED");
            eventMapper.updateById(event);
            return model(event, null);
        }
        FoalChannelRequest delivery = requestMapper.selectOne(Wrappers.<FoalChannelRequest>lambdaQuery()
            .eq(FoalChannelRequest::getOperation, "DELIVERY")
            .eq(FoalChannelRequest::getInternalOrderNo, mapping.getInternalId())
            .eq(FoalChannelRequest::getExternalOrderNo, event.getOrderNo())
            .orderByDesc(FoalChannelRequest::getRequestPk).last("limit 1"));
        if (delivery == null) {
            event.setStatus("EXCEPTION");
            event.setErrorReason("LOCAL_DELIVERY_REQUEST_MISSING");
            eventMapper.updateById(event);
            return model(event, null);
        }
        try {
            deliveryFactHandler.confirmExternalDelivery(mapping.getInternalId(), delivery.getRequestId(),
                event.getEventId(), event.getVin());
            delivery.setStatus("SUCCESS");
            delivery.setRecoveryStatus("RECOVERED");
            delivery.setEventTime(LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
            if (requestMapper.updateById(delivery) != 1) {
                throw new IllegalStateException("FOAL delivery request changed concurrently");
            }
            mapping.setLastEventTime(eventTime);
            mappingMapper.updateById(mapping);
            event.setStatus("SUCCESS");
            event.setErrorReason(null);
            eventMapper.updateById(event);
            return model(event, null);
        } catch (RuntimeException exception) {
            event.setStatus("EXCEPTION");
            event.setErrorReason("LOCAL_ADVANCE_FAILED");
            eventMapper.updateById(event);
            return model(event, null);
        }
    }

    private void verifyHeaders(String channelCode, String apiKey, String timestamp,
                               String nonce, String signature, String rawBody) {
        if (!properties.isEnabled()) {
            throw new FoalCallbackException(404, "NOT_FOUND", "callback disabled");
        }
        if (!StringUtils.hasText(channelCode) || !StringUtils.hasText(apiKey)
            || !StringUtils.hasText(timestamp) || !StringUtils.hasText(nonce) || !StringUtils.hasText(signature)) {
            throw new FoalCallbackException(401, "AUTH_REQUIRED", "authentication headers missing");
        }
        if (!properties.getCallback().getChannelCode().equalsIgnoreCase(channelCode)
            || !properties.getCallback().getApiKey().equals(apiKey)) {
            throw new FoalCallbackException(403, "CHANNEL_INVALID", "channel authentication failed");
        }
        long requestTime;
        try {
            requestTime = Long.parseLong(timestamp);
        } catch (NumberFormatException exception) {
            throw new FoalCallbackException(403, "TIMESTAMP_INVALID", "timestamp invalid");
        }
        long now = clock.millis();
        long window = properties.getCallback().getTimestampWindow().toMillis();
        if (requestTime < now - window || requestTime > now + window) {
            throw new FoalCallbackException(403, "TIMESTAMP_EXPIRED", "timestamp expired");
        }
        String expected = FoalSignatures.inbound(channelCode, apiKey, timestamp, nonce, rawBody,
            properties.getCallback().getSignSecret());
        if (!FoalSignatures.constantTimeEquals(expected, signature)) {
            throw new FoalCallbackException(403, "SIGNATURE_INVALID", "signature invalid");
        }
    }

    private void verifyTransport(boolean secure, String forwardedProto) {
        String environment = properties.getEnvironment() == null ? ""
            : properties.getEnvironment().toLowerCase(Locale.ROOT);
        boolean production = "prod".equals(environment) || "production".equals(environment);
        boolean https = secure || (forwardedProto != null && "https".equalsIgnoreCase(forwardedProto.split(",")[0].trim()));
        if (production && properties.getCallback().isRequireHttps() && !https) {
            throw new FoalCallbackException(400, "HTTPS_REQUIRED", "HTTPS required");
        }
    }

    private FoalInboundEvent event(String eventId) {
        return eventMapper.selectOne(Wrappers.<FoalInboundEvent>lambdaQuery()
            .eq(FoalInboundEvent::getEventId, eventId).last("limit 1"));
    }

    private static FoalModels.InboundEvent model(FoalInboundEvent event, String statusOverride) {
        return new FoalModels.InboundEvent(event.getEventId(), event.getEventType(), event.getEventTimestamp(),
            event.getOrderNo(), event.getVin(), event.getOwnerSystem(),
            statusOverride == null ? event.getStatus() : statusOverride);
    }

    private static String text(JsonNode node, String... names) {
        if (node != null) {
            for (String name : names) {
                JsonNode value = node.get(name);
                if (value != null && value.isValueNode() && !value.isNull()) {
                    return value.asText();
                }
            }
        }
        return null;
    }
}
