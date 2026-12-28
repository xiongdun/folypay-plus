package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险决策结果事件流消息契约，承载 Outbox 事件编号、场景、请求号、决策号、载荷及哈希。
 */
@Data
public class RemoteRiskDecisionEvent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String eventId;
    private String eventType;
    private String aggregateType;
    private String aggregateId;
    private String sceneCode;
    private String requestId;
    private Long decisionId;
    private Integer attemptNo;
    private String schemaVersion;
    private String payloadData;
    private String payloadHash;
    private String headersJson;
    private String traceId;
    private LocalDateTime occurredAt;
    private int attempts;
    private String lastError;
}
