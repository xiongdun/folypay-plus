package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 风险触发的加验指令 credit_risk_step_up。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_risk_step_up")
public class CreditRiskStepUp extends BaseEntity {
    @TableId(value = "step_up_id")
    private Long stepUpId;
    private String stepUpNo;
    private String requestId;
    private Long decisionId;
    private Long applyId;
    private Long customerId;
    private String riskDispositionCode;
    private String verificationType;
    private Long verificationOrderId;
    private Integer attemptLimit;
    private Integer attemptCount;
    /** PENDING/SENT/PASSED/FAILED/EXPIRED/CANCELLED/MANUAL_REVIEW */
    private String stepUpStatus;
    private String requiredFlag;
    private LocalDateTime earliestDisburseTime;
    private LocalDateTime expireTime;
    private LocalDateTime completedTime;
    private String resultJson;
    private String remark;
    @TableLogic
    private String delFlag;
}
