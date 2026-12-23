package com.folypay.credit.domain.vo;

import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 对账差异只读投影，证据已脱敏。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreditPaymentReconDiffVo extends BaseEntity {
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
    private String status;
    private String resolution;
    private String requestedBy;
    private String approvedBy;
    private String recoveryRequestId;
    private LocalDateTime requestedTime;
    private LocalDateTime approvedTime;
    private LocalDateTime resolvedTime;
    private Integer version;
}
