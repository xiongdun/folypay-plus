package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 策略版本、发布或实验晋级审批命令。
 */
@Data
public class RiskStrategyApprovalBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 授权审批人 */
    @NotBlank(message = "审批人不能为空")
    private String approver;
    /** 审批意见 */
    @Size(max = 500, message = "审批意见长度不能超过500")
    private String opinion;
}
