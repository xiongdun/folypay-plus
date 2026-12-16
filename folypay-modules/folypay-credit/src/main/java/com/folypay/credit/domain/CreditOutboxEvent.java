package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 信贷风险事件 Outbox credit_outbox_event。
 * 承载决策请求以及放款、还款、逾期、结清和催收事件，按事件类型分流投递。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_outbox_event")
public class CreditOutboxEvent extends BaseEntity {

    /** Outbox记录ID */
    @TableId(value = "outbox_id")
    private Long outboxId;

    /** 全局事件编号 */
    private String eventId;

    /** 事件类型，固定为RISK_DECISION_REQUEST */
    private String eventType;

    /** 聚合类型(CREDIT/LOAN) */
    private String aggregateType;

    /** 聚合业务ID */
    private String aggregateId;

    /** 决策场景编码 */
    private String sceneCode;

    /** 稳定业务请求流水号 */
    private String requestId;

    /** 风险上下文模式版本 */
    private String contextVersion;

    /** 固定风险决策请求JSON */
    private String payloadData;

    /** 请求报文SHA-256 */
    private String payloadHash;

    /** 风险决策ID */
    private Long decisionId;

    /** 已取得的风险结果JSON，用于本地回写恢复 */
    private String resultPayload;

    /** 投递状态(PENDING/PROCESSING/DECIDED/RETRY/SUCCESS) */
    private String publishStatus;

    /** 已重试次数 */
    private Integer retryCount;

    /** 最大重试次数 */
    private Integer maxRetryCount;

    /** 可投递时间 */
    private LocalDateTime availableTime;

    /** 下次重试时间 */
    private LocalDateTime nextRetryTime;

    /** 最近投递时间 */
    private LocalDateTime lastRetryTime;

    /** 完成时间 */
    private LocalDateTime publishedTime;

    /** 最近错误 */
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
