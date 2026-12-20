package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 方案确认或合同签署的credit回执
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentActionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String actionRequestId;
    private String receiptNo;
    /** SUCCESS/REJECTED/PROCESSING/FAILED/REVISION_PENDING/UNKNOWN */
    private String status;
    private String actionType;
    private String reason;
    private String requestHash;
    private LocalDateTime finishedTime;
    /** 合同修订回执可选字段;contractVersion为待确认/重签的新版本 */
    private Long contractId;
    private Integer previousContractVersion;
    private Integer contractVersion;
    private String contentResourceRef;
    /** 补件提交及原申请重评关联字段 */
    private Long riskDecisionId;
    private Long reassessmentDecisionId;
    private String reassessmentRequestId;
    private String itemCode;
    private String riskResult;
    private String reviewStatus;
}
