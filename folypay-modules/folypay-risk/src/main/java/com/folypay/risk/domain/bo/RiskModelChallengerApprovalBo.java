package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 模型挑战者晋级审批请求。 */
@Data
public class RiskModelChallengerApprovalBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 审批人 */
    @NotBlank(message = "审批人不能为空")
    private String approver;
    /** 审批意见 */
    private String opinion;
}
