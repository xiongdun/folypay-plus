package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 风险证据授权摘要及既有风控详情页跳转，访问需要独立权限并记录审计。
 */
@Data
public class CreditAuditRiskEvidenceVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String businessType;

    private Long businessId;

    private String businessNo;

    private Long riskDecisionId;

    private String riskRequestId;

    private String riskDetailRoute;

    private CreditRemoteSummaryVo summary;
}
