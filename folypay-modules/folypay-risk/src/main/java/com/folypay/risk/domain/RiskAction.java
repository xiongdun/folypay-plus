package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 贷后风险处置任务，重试始终沿用 actionRequestId。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_action")
public class RiskAction extends BaseEntity {
    @TableId("action_id")
    private Long actionId;
    private String actionRequestId;
    private Long alertId;
    private Long decisionId;
    private String sourceEventId;
    private Long customerId;
    private Long creditContractId;
    private Long loanContractId;
    private String actionType;
    private String actionMode;
    private String approvalStatus;
    private Long approvedBy;
    private LocalDateTime approvedTime;
    private String actionStatus;
    private BigDecimal suggestAmount;
    private String currency;
    private String requestPayload;
    private String responsePayload;
    private Integer attemptNo;
    private Integer retryCount;
    private Integer maxRetryCount;
    private LocalDateTime nextRetryTime;
    private LocalDateTime lastRequestTime;
    private LocalDateTime timeoutTime;
    private String creditReceiptNo;
    private String creditStatus;
    private String creditRejectReason;
    private String lastError;
    private LocalDateTime finishedTime;
    private String reconcileStatus;
    private LocalDateTime reconcileTime;
    private String effectStatus;
    private LocalDateTime effectObservationEnd;
    private String effectResult;
    private String remark;
    @TableLogic
    private String delFlag;
}
