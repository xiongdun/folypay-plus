package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import com.folypay.credit.domain.CreditRiskStepUp;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 风险加验指令视图对象。 */
@Data
@AutoMapper(target = CreditRiskStepUp.class)
public class CreditRiskStepUpVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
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
    private String stepUpStatus;
    private String requiredFlag;
    private LocalDateTime earliestDisburseTime;
    private LocalDateTime expireTime;
    private LocalDateTime completedTime;
    private String resultJson;
    private String remark;
}
