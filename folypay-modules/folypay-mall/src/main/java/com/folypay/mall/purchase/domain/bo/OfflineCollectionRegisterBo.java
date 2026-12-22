package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 员工登记线下实收，登记不代表最终收款成功。 */
@Data
public class OfflineCollectionRegisterBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 128)
    private String requestId;
    @NotBlank(message = "收款渠道不能为空")
    private String channel;
    @NotNull(message = "实收金额不能为空")
    @DecimalMin(value = "0.01", message = "实收金额必须大于零")
    private BigDecimal amount;
    @NotBlank(message = "币种不能为空")
    private String currency;
    @NotBlank(message = "收款凭证不能为空")
    @Size(max = 500)
    private String evidenceRef;
}
