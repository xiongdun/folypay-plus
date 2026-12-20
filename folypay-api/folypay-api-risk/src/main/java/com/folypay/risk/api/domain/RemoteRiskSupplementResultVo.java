package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 客户补件受理及其关联重评结果。 */
@Data
public class RemoteRiskSupplementResultVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String requestId;
    private Long decisionId;
    private Long reassessmentDecisionId;
    private String reassessmentRequestId;
    private String processStatus;
    private String riskResult;
    private Boolean finalFlag;
    private Boolean duplicated;
    private String reviewStatus;
}
