package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 客户在核准后选择首付与期数请求。 */
@Data
public class PurchaseCreditSelectBo implements Serializable {
    @NotBlank(message = "请求号不能为空")
    private String requestId;
    @NotNull(message = "首付金额不能为空")
    @DecimalMin(value = "0", inclusive = false, message = "首付金额必须大于0")
    private BigDecimal downPayment;
    @NotNull(message = "期数不能为空")
    @Min(value = 1, message = "期数必须大于0")
    private Integer term;
}
