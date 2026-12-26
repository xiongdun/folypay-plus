package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** credit 风险处置回执及同一请求号对账视图。 */
@Data
public class RemoteCreditActionVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String actionRequestId;
    private String receiptNo;
    /** SUCCESS/REJECTED/PROCESSING/FAILED */
    private String status;
    private String actionType;
    private String reason;
    private String lineStatus;
    private BigDecimal totalAmount;
    private BigDecimal availableAmount;
    private Long collectionRecordId;
    private String requestHash;
    private LocalDateTime finishedTime;
    /** 合同修订回执可选字段。 */
    private Long contractId;
    private Integer previousContractVersion;
    private Integer contractVersion;
    private String contentResourceRef;
    /** 补件提交回执可选字段。 */
    private Long riskDecisionId;
    private Long reassessmentDecisionId;
    private String reassessmentRequestId;
    private String itemCode;
    private String riskResult;
    private String reviewStatus;
    /** 风险触发加验回执：验证订单、所需类型、剩余次数与截止时间 */
    private java.util.List<Long> verificationOrderIds = new java.util.ArrayList<>();
    private java.util.List<String> requiredVerifications = new java.util.ArrayList<>();
    private Integer remainingAttempts;
    private LocalDateTime verificationExpireTime;
    /** 额度调整回执：前后额度与期限利率 */
    private BigDecimal previousAmount;
    private BigDecimal adjustedAmount;
    private Integer previousTerm;
    private Integer adjustedTerm;
    private BigDecimal previousRate;
    private BigDecimal adjustedRate;
    private String lineChangeType;
    /** 催收结构化回执 */
    private Long collectionCaseId;
    private Long promiseId;
    private String caseStatus;
    private String promiseStatus;
    private String structuredResult;
    /** 延迟放款最早允许时间 */
    private LocalDateTime earliestDisburseTime;
}
