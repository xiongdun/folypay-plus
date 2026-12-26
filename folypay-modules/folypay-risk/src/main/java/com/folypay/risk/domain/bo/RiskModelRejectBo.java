package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 模型版本驳回请求。 */
@Data
public class RiskModelRejectBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 驳回审批人ID */
    @NotNull(message = "驳回审批人不能为空")
    private Long approverId;
    /** 驳回原因 */
    @NotBlank(message = "驳回原因不能为空")
    private String opinion;
}
