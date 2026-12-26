package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 客户/门店只读支付投影，来自服务端支付交易，不含原始报文或完整账号。 */
@Data
public class RemoteInstallmentPaymentVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String paymentNo;
    private String paymentType;
    private String businessRequestNo;
    private String businessNo;
    private String mallOrderNo;
    private Long repayApplyId;
    private Integer periodNo;
    private BigDecimal amount;
    private String currency;
    private BigDecimal receivedAmount;
    private BigDecimal feeAmount;
    private BigDecimal taxAmount;
    private String channel;
    private String provider;
    private String merchantId;
    private String payUrl;
    private String paymentInstruction;
    private String referenceNo;
    private LocalDateTime validUntil;
    private String status;
    private String channelResult;
    private String finalFlag;
    private String channelTradeNo;
    private String failureCode;
    private String failureMessage;
    private String localPostingStatus;
    private String postingError;
    private String manualReviewStatus;
    private String manualReviewReason;
    private LocalDateTime acceptedTime;
    private LocalDateTime finalTime;
    private LocalDateTime postedTime;
    private Integer version;
    private LocalDateTime queriedAt;
}
