package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 已验签支付渠道通知；原始报文只以受控加密引用/密文保存。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_payment_event")
public class CreditPaymentEvent extends BaseEntity {

    @TableId(value = "event_pk")
    private Long eventPk;
    private String eventId;
    private String channel;
    private String provider;
    private String merchantId;
    private String nonce;
    private String eventType;
    private String channelTradeNo;
    private String merchantOrderNo;
    private String businessRequestNo;
    private String billNo;
    private String payloadData;
    private String payloadHash;
    private String signatureHash;
    private String verifiedFlag;
    private String eventStatus;
    private LocalDateTime eventTime;
    private LocalDateTime receivedTime;
    private LocalDateTime processedTime;
    /** RECEIVED/PROCESSING/PROCESSED/IGNORED_STALE/EXCEPTION。 */
    private String status;
    /** NEW/LEGACY/UNKNOWN。 */
    private String ownership;
    private Long paymentOrderId;
    private String errorCode;
    private String errorMessage;
    private Integer retryCount;
    @Version
    private Integer version;
    private String remark;
    @TableLogic
    private String delFlag;
}
