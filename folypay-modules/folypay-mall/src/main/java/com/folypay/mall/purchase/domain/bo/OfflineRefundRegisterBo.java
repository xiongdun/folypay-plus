package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 员工登记线下退款，客户确认后才成为最终退款。 */
@Data
public class OfflineRefundRegisterBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 128)
    private String requestId;
    @NotBlank(message = "退款渠道不能为空")
    private String channel;
    @NotNull(message = "退款金额不能为空")
    @DecimalMin(value = "0.01", message = "退款金额必须大于零")
    private BigDecimal amount;
    @NotBlank(message = "币种不能为空")
    private String currency;
    @NotBlank(message = "退款凭证不能为空")
    @Size(max = 500)
    private String evidenceRef;
}
