package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险 Outbox 事件 risk_outbox_event。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_outbox_event")
public class RiskOutboxEvent extends BaseEntity {

    /** Outbox记录ID */
    @TableId(value = "outbox_id")
    private Long outboxId;
    /** Outbox事件编号(唯一) */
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
    @Version
    private Integer version;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
