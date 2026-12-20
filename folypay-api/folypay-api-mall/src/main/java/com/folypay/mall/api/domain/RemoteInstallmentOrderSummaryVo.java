package com.folypay.mall.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 信贷管理端只读使用的分期订单摘要，不包含联系人、地址、支付凭证等敏感字段。
 *
 * @author xiongdun
 * @since 2026/12/20
 */
@Data
public class RemoteInstallmentOrderSummaryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long orderId;

    private String orderNo;

    private String status;

    private String source;

    private String payType;

    private String currency;

    private BigDecimal totalAmount;

    private BigDecimal downPayment;

    private BigDecimal installmentAmount;

    private Integer installmentTerm;

    private String downPaymentStatus;

    private String creditApplyNo;

    private String creditContractNo;

    private String billNo;

    private String loanRequestId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
