package com.folypay.mall.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/** 客户首付/还款支付发起参数，客户和订单归属由服务端登录上下文校验。 */
@Data
public class AppInstallmentPaymentBo {
    @NotBlank
    @Size(max = 128)
    private String requestId;
    @Size(max = 32)
    private String channel;
    private BigDecimal amount;
    @Size(max = 64)
    private String billNo;
    private Integer periodNo;
    private Long repayApplyId;
    private Boolean earlySettlement;
}
