package com.folypay.risk.domain.bo;

import com.folypay.risk.domain.RiskOutboxEvent;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险 Outbox 事件业务对象 risk_outbox_event。
 */
@Data
@AutoMapper(target = RiskOutboxEvent.class, reverseConvertGenerate = false)
public class RiskOutboxEventBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Outbox记录ID */
    private Long outboxId;
    /** Outbox事件编号 */
    private String eventId;
    /** 事件类型 */
    private String eventType;
    /** 聚合类型 */
    private String aggregateType;
    /** 聚合业务ID */
    private String aggregateId;
    /** 决策场景编码 */
    private String sceneCode;
    /** 原业务请求流水号 */
    private String requestId;
    /** 事件模式版本 */
    private String schemaVersion;
    /** 待发布事件报文(JSON) */
    private String payloadData;
    /** 事件报文SHA-256哈希 */
    private String payloadHash;
    /** 消息头及路由信息(JSON) */
    private String headersJson;
    /** 链路追踪ID */
    private String traceId;
    /** 发布状态 */
    private String publishStatus;
    /** 已重试次数 */
    private Integer retryCount;
    /** 最大重试次数 */
    private Integer maxRetryCount;
    /** 可投递时间 */
    private LocalDateTime availableTime;
    /** 下次重试时间 */
    private LocalDateTime nextRetryTime;
    /** 最近重试时间 */
    private LocalDateTime lastRetryTime;
    /** 发布成功时间 */
    private LocalDateTime publishedTime;
    /** 最近发布错误 */
    private String lastError;
    /** 乐观锁 */
    private Integer version;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
