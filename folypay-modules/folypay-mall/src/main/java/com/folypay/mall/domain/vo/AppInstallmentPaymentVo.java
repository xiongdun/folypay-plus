package com.folypay.mall.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 客户支付页只读投影；外部返回后必须重新查询/恢复，处理中不显示成功。 */
@Data
public class AppInstallmentPaymentVo {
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
    private LocalDateTime queriedAt;
}
