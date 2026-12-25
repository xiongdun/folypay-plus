package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 首付、放款、还款统一支付交易事实。
 *
 * <p>渠道受理、资金终态和本地账务结果是三个不同的维度，分别由 status、
 * channelResult/finalFlag 与 localPostingStatus 记录。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_payment_order")
public class CreditPaymentOrder extends BaseEntity {

    @TableId(value = "payment_order_id")
    private Long paymentOrderId;
    /** 对外可展示的支付单号，不等同于业务请求号。 */
    private String paymentNo;
    /** DOWN_PAYMENT/DISBURSEMENT/REPAYMENT。 */
    private String paymentType;
    /** 业务类型内唯一的稳定请求号。 */
    private String businessRequestNo;
    /** 业务单号：订单号、用信申请号或还款申请号。 */
    private String businessNo;
    private Long businessId;
    private Long customerId;
    private Long creditContractId;
    private Long loanApplyId;
    private Long loanContractId;
    private Long repayApplyId;
    private Integer periodNo;
    private String mallOrderNo;
    private BigDecimal amount;
    private String currency;
    /** 渠道确认的实收/实付金额。 */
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
    /** CREATED/WAIT_PAY/PROCESSING/UNKNOWN/RECOVERING/SUCCESS/FAILED/EXPIRED。 */
    private String status;
    /** NONE/PROCESSING/SUCCESS/FAILED/EXPIRED。 */
    private String channelResult;
    /** Y 表示渠道资金终态，终态不得被乱序结果改写。 */
    private String finalFlag;
    private String channelTradeNo;
    private String failureCode;
    private String failureMessage;
    /** NONE/PENDING/PROCESSING/POSTED/FAILED：本地账务/核销/交付联动结果。 */
    private String localPostingStatus;
    private String postingError;
    /** NONE/RESOLVED：人工核对仅解除客户端阻塞，不代表本地入账完成。 */
    private String manualReviewStatus;
    private String manualReviewedBy;
    private LocalDateTime manualReviewedTime;
    private String manualReviewReason;
    private Integer recoveryCount;
    private LocalDateTime lastRecoveryTime;
    private LocalDateTime nextRecoveryTime;
    private LocalDateTime acceptedTime;
    private LocalDateTime finalTime;
    private LocalDateTime postedTime;
    /** 业务重试的新支付交易关联原交易，不覆盖原请求号。 */
    private Long retryOfOrderId;
    @Version
    private Integer version;
    private String remark;
    @TableLogic
    private String delFlag;
}
