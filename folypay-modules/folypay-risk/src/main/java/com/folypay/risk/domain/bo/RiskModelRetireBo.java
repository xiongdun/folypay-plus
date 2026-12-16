package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 模型授权退役请求。 */
@Data
public class RiskModelRetireBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 授权操作人ID */
    @NotNull(message = "退役授权人不能为空")
    private Long operatorId;
    /** 退役原因 */
    @NotBlank(message = "退役原因不能为空")
    private String reason;
}
