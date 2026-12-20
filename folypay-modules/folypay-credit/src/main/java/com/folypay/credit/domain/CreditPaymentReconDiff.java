package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 渠道对账快照与本地支付交易的一条可审计差异。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_payment_recon_diff")
public class CreditPaymentReconDiff extends BaseEntity {

    @TableId(value = "diff_id")
    private Long diffId;
    private Long batchId;
    private Long paymentOrderId;
    private String channelTradeNo;
    private String channelBusinessRequestNo;
    private String diffType;
    private String channelStatus;
    private String localStatus;
    private BigDecimal localAmount;
    private BigDecimal channelAmount;
    private String localCurrency;
    private String channelCurrency;
    private String localMerchantId;
    private String channelMerchantId;
    private String ownership;
    private String evidenceJson;
    /** OPEN/AUTO_RECOVERING/AUTO_RECOVERED/MANUAL_REQUIRED/APPROVED/RESOLVED/REJECTED。 */
    private String status;
    private String resolution;
    private String requestedBy;
    private String approvedBy;
    private String recoveryRequestId;
    private LocalDateTime requestedTime;
    private LocalDateTime approvedTime;
    private LocalDateTime resolvedTime;
    @Version
    private Integer version;
    private String remark;
}
