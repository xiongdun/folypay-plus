package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 贷后风险事件接收记录 risk_event。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_event")
public class RiskEvent extends BaseEntity {

    /** 风险事件记录ID */
    @TableId(value = "event_record_id")
    private Long eventRecordId;
    /** 全局事件编号 */
    private String eventId;
    /** 事件类型 */
    private String eventType;
    /** 事件模式版本 */
    private String schemaVersion;
    /** 链路追踪ID */
    private String traceId;
    /** 业务类型 */
    private String bizType;
    /** 业务单据ID */
    private Long bizId;
    /** 业务单据号 */
    private String bizNo;
    /** 客户ID */
    private Long customerId;
    /** 产品ID */
    private Long productId;
    /** credit 授信合同关联ID */
    private Long creditContractId;
    /** credit 借据关联ID */
    private Long loanContractId;
    private Long scheduleId;
    private Long repayApplyId;
    private Long collectionRecordId;
    /** 业务发生时间 */
    private LocalDateTime occurredTime;
    /** 接收时间 */
    private LocalDateTime receivedTime;
    /** 风险计算可用时间 */
    private LocalDateTime availableTime;
    private BigDecimal eventAmount;
    private String currency;
    private Integer overdueDays;
    private LocalDateTime dueTime;
    private LocalDateTime promiseTime;
    private String collectionType;
    private String collectionResult;
    private String calculationVersion;
    /** 完整事件快照JSON */
    private String payloadData;
    /** 事件报文SHA-256哈希 */
    private String payloadHash;
    /** 接收处理状态 */
    private String processStatus;
    /** 晚到事件标记 */
    private String lateFlag;
    /** 需要重算标记 */
    private String recalcFlag;
    private String recalcReason;
    private String errorMsg;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
