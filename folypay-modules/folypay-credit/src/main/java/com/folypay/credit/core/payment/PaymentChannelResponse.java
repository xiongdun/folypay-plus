package com.folypay.credit.core.payment;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 渠道创建、支付指令或查单的标准化响应；ACCEPTED/PROCESSING 均不是资金成功。 */
@Data
public class PaymentChannelResponse {
    private String status;
    private String channelStatus;
    private String channelTradeNo;
    private String payUrl;
    private String paymentInstruction;
    private String referenceNo;
    private LocalDateTime validUntil;
    /** 渠道返回的业务本金/批准金额，用于和手续费/税费/总实付分开核对。 */
    private BigDecimal amount;
    private BigDecimal receivedAmount;
    private BigDecimal feeAmount;
    private BigDecimal taxAmount;
    private String currency;
    private String failureCode;
    private String failureMessage;
    private LocalDateTime finalTime;
    private Integer httpStatus;
    private String responseRef;
}
