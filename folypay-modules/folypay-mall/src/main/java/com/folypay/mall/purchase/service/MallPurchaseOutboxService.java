package com.folypay.mall.purchase.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.mall.purchase.domain.MallPurchaseOutbox;
import com.folypay.mall.purchase.mapper.MallPurchaseOutboxMapper;
import com.folypay.mall.core.MallTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

/**
 * 商城流程命令 Outbox。只负责可靠保存命令，业务结果仍以目标领域记录为准。
 */
@Service
@RequiredArgsConstructor
public class MallPurchaseOutboxService {

    private final MallPurchaseOutboxMapper outboxMapper;
    private final JsonMapper jsonMapper;

    /**
     * 在当前本地事务内登记待投递命令，事件幂等键由业务类型和稳定请求号确定。
     */
    public MallPurchaseOutbox enqueue(String eventType, String aggregateType, Long aggregateId,
                                     String requestId, Object payload) {
        String eventId = aggregateType + ":" + aggregateId + ":" + eventType + ":" + requestId;
        MallPurchaseOutbox existing = outboxMapper.lambda()
            .eq(MallPurchaseOutbox::getEventId, eventId).one();
        if (existing != null) {
            return existing;
        }
        LocalDateTime now = MallTime.now();
        MallPurchaseOutbox outbox = new MallPurchaseOutbox();
        outbox.setOutboxId(IdWorker.getId());
        outbox.setEventId(DigestUtil.sha256Hex(eventId));
        outbox.setEventType(eventType);
        outbox.setAggregateType(aggregateType);
        outbox.setAggregateId(aggregateId);
        outbox.setRequestId(requestId);
        outbox.setPayloadJson(jsonMapper.writeValueAsString(payload));
        outbox.setStatus("PENDING");
        outbox.setAttemptCount(0);
        outbox.setNextRetryTime(now);
        outbox.setVersion(0);
        outbox.setDelFlag("0");
        outbox.setCreateTime(now);
        outboxMapper.insert(outbox);
        return outbox;
    }
}
