package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 风险变量版本退役请求。 */
@Data
public class RiskVariableRetireBo implements Serializable {

    /** 退役原因，用于审计追溯。 */
    @NotBlank(message = "退役原因不能为空")
    @Size(max = 300, message = "退役原因长度不能超过300")
    private String reason;
}
