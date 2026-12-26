package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 模型挑战者退出或回退请求。 */
@Data
public class RiskModelChallengerExitBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 操作人 */
    @NotBlank(message = "操作人不能为空")
    private String operator;
    /** 退出原因 */
    @NotBlank(message = "退出原因不能为空")
    private String reason;
}
