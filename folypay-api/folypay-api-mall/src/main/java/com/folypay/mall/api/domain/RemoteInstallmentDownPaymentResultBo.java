package com.folypay.mall.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 首付受理、未知或最终结果回写；仅最终SUCCESS可满足交付首付门禁。 */
@Data
public class RemoteInstallmentDownPaymentResultBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String orderNo;
    private Long customerId;
    private String paymentNo;
    private String businessRequestNo;
    private String result;
    private String finalFlag;
    private BigDecimal amount;
    private String currency;
    private BigDecimal receivedAmount;
    private BigDecimal feeAmount;
    private BigDecimal taxAmount;
    private String channel;
    private String channelTradeNo;
    private String referenceNo;
    private String payUrl;
    private String paymentInstruction;
    private LocalDateTime validUntil;
    private LocalDateTime paidTime;
    private String message;
}
