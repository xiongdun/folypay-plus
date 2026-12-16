package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 模型部署批准请求，制品原文用于批准前再次核验哈希。 */
@Data
public class RiskModelApprovalBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 批准人ID */
    @NotNull(message = "批准人不能为空")
    private Long approverId;
    /** 审批意见 */
    @NotBlank(message = "审批意见不能为空")
    private String opinion;
    /** 待批准制品内容 */
    @NotBlank(message = "待批准制品内容不能为空")
    private String artifactContent;
}
