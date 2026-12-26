package com.folypay.credit.domain.vo;

import com.folypay.credit.domain.CreditRiskAction;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** credit 风险处置查询对象。 */
@Data
@AutoMapper(target = CreditRiskAction.class)
public class CreditRiskActionVo implements Serializable {
    private Long creditActionId;
    private String actionRequestId;
    private String actionType;
    private Long alertId;
    private String receiptNo;
    private String actionStatus;
    private String responsePayload;
    private String rejectReason;
    private Long decisionId;
    private String structuredResult;
    private LocalDateTime earliestDisburseTime;
    private BigDecimal previousAmount;
    private BigDecimal adjustedAmount;
    private String lineChangeType;
}
