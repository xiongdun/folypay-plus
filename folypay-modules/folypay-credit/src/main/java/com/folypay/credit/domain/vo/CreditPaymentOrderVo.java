package com.folypay.credit.domain.vo;

import com.folypay.common.mybatis.core.domain.BaseEntity;
import com.folypay.credit.domain.CreditPaymentOrder;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 支付交易只读投影，不含原始报文、密钥或完整银行账号。 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = CreditPaymentOrder.class)
public class CreditPaymentOrderVo extends BaseEntity {
    private Long paymentOrderId;
    private String paymentNo;
    private String paymentType;
    private String businessRequestNo;
    private String businessNo;
    private Long businessId;
    private Long customerId;
    private Long loanContractId;
    private Long repayApplyId;
    private Integer periodNo;
    private String mallOrderNo;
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
    private String manualReviewedBy;
    private LocalDateTime manualReviewedTime;
    private String manualReviewReason;
    private Integer recoveryCount;
    private LocalDateTime nextRecoveryTime;
    private LocalDateTime acceptedTime;
    private LocalDateTime finalTime;
    private LocalDateTime postedTime;
    private Long retryOfOrderId;
    private Integer version;
}
