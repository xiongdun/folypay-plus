package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/** 客户 H5 首付/还款统一支付发起命令，客户身份由商城登录上下文提供。 */
@Data
public class RemoteInstallmentPaymentBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String paymentType;
    private String requestId;
    private Long customerId;
    private String mallOrderNo;
    private String billNo;
    private Long repayApplyId;
    private BigDecimal amount;
    private String currency;
    private String channel;
    private Integer periodNo;
    private Boolean earlySettlement;
}
