package com.folypay.risk.core.decision;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.enums.OutboxStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 构造与决策结果使用同一确定性键的 Outbox 事件。
 */
@Component
@RequiredArgsConstructor
public class RiskDecisionOutboxFactory {

    private final JsonMapper jsonMapper;
    private final DecisionResponseMapper responseMapper;

    /**
     * 创建待发布决策事件。
     *
     * @param decision 当前决策结果
     * @param eventType 事件类型
     * @return 待发布 Outbox 实体
     */
    public RiskOutboxEvent create(RiskDecision decision, String eventType) {
        String payload = jsonMapper.writeValueAsString(responseMapper.toRemote(decision));
        RiskOutboxEvent event = new RiskOutboxEvent();
        event.setEventId(eventType + "-" + decision.getDecisionId() + "-" + decision.getAttemptNo());
        event.setEventType(eventType);
        event.setAggregateType("DECISION");
        event.setAggregateId(decision.getDecisionId().toString());
        event.setSceneCode(decision.getSceneCode());
        event.setRequestId(decision.getRequestId());
        event.setSchemaVersion("1.0");
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        event.setHeadersJson(jsonMapper.writeValueAsString(Map.of("sceneCode", decision.getSceneCode())));
        event.setTraceId(decision.getTraceId());
        event.setPublishStatus(OutboxStatus.PENDING.getCode());
        event.setRetryCount(0);
        event.setMaxRetryCount(10);
        event.setAvailableTime(LocalDateTime.now());
        event.setLastError("");
        return event;
    }
}
