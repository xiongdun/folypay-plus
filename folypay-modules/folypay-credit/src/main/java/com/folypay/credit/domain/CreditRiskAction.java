package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** credit 风险处置幂等记录及回执。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_risk_action")
public class CreditRiskAction extends BaseEntity {
    @TableId("credit_action_id")
    private Long creditActionId;
    private String actionRequestId;
    private String actionType;
    private Long alertId;
    private String requestPayload;
    private String requestHash;
    private String receiptNo;
    private String actionStatus;
    private String responsePayload;
    private String rejectReason;
    private Long decisionId;
    private String structuredResult;
    private LocalDateTime earliestDisburseTime;
    private BigDecimal previousAmount;
    private BigDecimal adjustedAmount;
    private Integer previousTerm;
    private Integer adjustedTerm;
    private BigDecimal previousRate;
    private BigDecimal adjustedRate;
    private String lineChangeType;
    private Long collectionCaseId;
    private Long promiseId;
    @TableLogic
    private String delFlag;
}
