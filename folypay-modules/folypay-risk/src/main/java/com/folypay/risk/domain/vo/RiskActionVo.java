package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskAction;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 风险处置查询对象。 */
@Data
@AutoMapper(target = RiskAction.class)
public class RiskActionVo implements Serializable {
    private Long actionId;
    private String actionRequestId;
    private Long alertId;
    private String actionType;
    private String actionStatus;
    private String creditStatus;
    private String creditRejectReason;
    private String lastError;
    private Integer attemptNo;
    private Integer retryCount;
    private LocalDateTime nextRetryTime;
    private String reconcileStatus;
    private String effectStatus;
    private String effectResult;
}
