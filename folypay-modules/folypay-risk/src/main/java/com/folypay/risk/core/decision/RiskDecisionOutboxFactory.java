package com.folypay.risk.core.decision;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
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
        return create(decision, eventType, Map.of(), "");
    }

    /**
     * 创建带指令明细的 Outbox 事件；同一指令键保持确定性事件编号用于重复投递幂等。
     *
     * @param decision 当前决策结果
     * @param eventType 事件类型
     * @param details 补件或加验指令明细
     * @param instructionKey 指令稳定键，空表示事件本身唯一
     * @return 待发布 Outbox 实体
     */
    public RiskOutboxEvent create(RiskDecision decision, String eventType, Map<String, Object> details,
                                  String instructionKey) {
        RemoteRiskDecisionVo remote = responseMapper.toRemote(decision);
        if (details != null && !details.isEmpty()) {
            remote.getExtensions().putAll(details);
        }
        String payload = jsonMapper.writeValueAsString(remote);
        RiskOutboxEvent event = new RiskOutboxEvent();
        String suffix = instructionKey == null || instructionKey.isBlank() ? "" : "-" + instructionKey;
        event.setEventId(eventType + "-" + decision.getDecisionId() + "-" + decision.getAttemptNo() + suffix);
        event.setEventType(eventType);
        event.setAggregateType("DECISION");
        event.setAggregateId(decision.getDecisionId().toString());
        event.setSceneCode(decision.getSceneCode());
        event.setRequestId(decision.getRequestId());
        event.setSchemaVersion("1.0");
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        Map<String, Object> headers = new java.util.LinkedHashMap<>();
        headers.put("sceneCode", decision.getSceneCode() == null ? "" : decision.getSceneCode());
        headers.put("eventType", eventType);
        headers.put("attemptNo", decision.getAttemptNo() == null ? 0 : decision.getAttemptNo());
        if (details != null && !details.isEmpty()) {
            headers.put("instructionType", details.getOrDefault("instructionType", eventType));
        }
        event.setHeadersJson(jsonMapper.writeValueAsString(headers));
        event.setTraceId(decision.getTraceId());
        event.setPublishStatus(OutboxStatus.PENDING.getCode());
        event.setRetryCount(0);
        event.setMaxRetryCount(10);
        event.setAvailableTime(LocalDateTime.now());
        event.setLastError("");
        return event;
    }
}
