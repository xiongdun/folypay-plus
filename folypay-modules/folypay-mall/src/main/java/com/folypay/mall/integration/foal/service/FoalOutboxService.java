package com.folypay.mall.integration.foal.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalClientException;
import com.folypay.mall.integration.foal.client.FoalSignatures;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalOutboxEvent;
import com.folypay.mall.integration.foal.mapper.FoalOutboxEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

/** FOAL 签约和交付通知 Outbox；HTTP 发出不等于本地业务完成。 */
@Service
@RequiredArgsConstructor
public class FoalOutboxService {

    private final FoalOutboxEventMapper outboxMapper;
    private final FoalClient client;
    private final JsonMapper jsonMapper;
    private final FoalIntegrationProperties properties;

    @Transactional(rollbackFor = Exception.class)
    public FoalOutboxEvent enqueueContractSigned(String orderNo, String requestId, Object payload) {
        return enqueue("CONTRACT_SIGNED", orderNo, requestId, payload);
    }

    @Transactional(rollbackFor = Exception.class)
    public FoalOutboxEvent enqueueVehicleDelivered(String orderNo, String deliveryRequestId, Object payload) {
        return enqueue("VEHICLE_DELIVERED", orderNo, deliveryRequestId, payload);
    }

    public int dispatch(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        List<FoalOutboxEvent> events = outboxMapper.selectList(Wrappers.<FoalOutboxEvent>lambdaQuery()
            .in(FoalOutboxEvent::getStatus, "PENDING", "PROCESSING", "RETRY")
            .and(wrapper -> wrapper.isNull(FoalOutboxEvent::getNextRetryTime)
                .or().le(FoalOutboxEvent::getNextRetryTime, LocalDateTime.now()))
            .orderByAsc(FoalOutboxEvent::getOutboxId).last("limit " + limit));
        int sent = 0;
        for (FoalOutboxEvent event : events) {
            if (markProcessing(event)) {
                sent += deliver(event) ? 1 : 0;
            }
        }
        return sent;
    }

    private FoalOutboxEvent enqueue(String eventType, String orderNo, String requestId, Object payload) {
        String eventId = "FOAL:" + eventType + ":" + orderNo + ":" + requestId;
        String raw = jsonMapper.writeValueAsString(payload);
        String hash = FoalSignatures.sha256(raw);
        FoalOutboxEvent existing = find(eventId);
        if (existing != null) {
            if (!hash.equals(existing.getPayloadHash())) {
                throw new ServiceException("FOAL Outbox eventId 已用于不同报文");
            }
            return existing;
        }
        FoalOutboxEvent event = new FoalOutboxEvent();
        event.setEventId(eventId);
        event.setEventType(eventType);
        event.setOrderNo(orderNo);
        event.setRequestId(requestId);
        event.setPayloadData(raw);
        event.setPayloadHash(hash);
        event.setStatus("PENDING");
        event.setRetryCount(0);
        event.setMaxRetryCount(properties.getReconcile().getMaxRetryCount());
        event.setNextRetryTime(LocalDateTime.now());
        event.setVersion(0);
        try {
            outboxMapper.insert(event);
            return event;
        } catch (DuplicateKeyException exception) {
            FoalOutboxEvent concurrent = find(eventId);
            if (concurrent != null && hash.equals(concurrent.getPayloadHash())) {
                return concurrent;
            }
            throw exception;
        }
    }

    private boolean markProcessing(FoalOutboxEvent event) {
        event.setStatus("PROCESSING");
        event.setLastAttemptTime(LocalDateTime.now());
        event.setNextRetryTime(LocalDateTime.now().plusMinutes(1));
        return outboxMapper.updateById(event) == 1;
    }

    private boolean deliver(FoalOutboxEvent event) {
        long started = System.nanoTime();
        try {
            Object payload = jsonMapper.readTree(event.getPayloadData());
            client.notify(event.getEventType(), event.getEventId(), payload);
            FoalOutboxEvent current = outboxMapper.selectById(event.getOutboxId());
            current.setStatus("SUCCESS");
            current.setPublishedTime(LocalDateTime.now());
            current.setNextRetryTime(null);
            current.setCostMs((System.nanoTime() - started) / 1_000_000L);
            current.setLastError(null);
            return outboxMapper.updateById(current) == 1;
        } catch (RuntimeException exception) {
            FoalOutboxEvent current = outboxMapper.selectById(event.getOutboxId());
            int retry = (current.getRetryCount() == null ? 0 : current.getRetryCount()) + 1;
            current.setRetryCount(retry);
            current.setStatus(retry >= current.getMaxRetryCount() ? "DEAD" : "RETRY");
            current.setNextRetryTime(LocalDateTime.now().plusSeconds(Math.min(300L, retry * 5L)));
            current.setCostMs((System.nanoTime() - started) / 1_000_000L);
            current.setLastError(exception instanceof FoalClientException clientException
                ? clientException.getCategory().name() : exception.getClass().getSimpleName());
            outboxMapper.updateById(current);
            return false;
        }
    }

    private FoalOutboxEvent find(String eventId) {
        return outboxMapper.selectOne(Wrappers.<FoalOutboxEvent>lambdaQuery()
            .eq(FoalOutboxEvent::getEventId, eventId).last("limit 1"));
    }
}
