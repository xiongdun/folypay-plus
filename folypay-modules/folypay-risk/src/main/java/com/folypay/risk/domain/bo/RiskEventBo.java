package com.folypay.risk.domain.bo;

import com.folypay.risk.domain.RiskEvent;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险事件接收业务对象。
 */
@Data
@AutoMapper(target = RiskEvent.class, reverseConvertGenerate = false)
public class RiskEventBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 风险事件记录ID */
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
}
