package com.folypay.credit.domain.vo;

import com.folypay.common.mybatis.core.domain.BaseEntity;
import com.folypay.credit.domain.CreditPaymentEvent;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 支付通知脱敏投影，不返回原始或加密报文。 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = CreditPaymentEvent.class)
public class CreditPaymentEventVo extends BaseEntity {
    private Long eventPk;
    private String eventId;
    private String channel;
    private String provider;
    private String merchantId;
    private String eventType;
    private String channelTradeNo;
    private String businessRequestNo;
    private String payloadHash;
    private String verifiedFlag;
    private String eventStatus;
    private LocalDateTime eventTime;
    private LocalDateTime receivedTime;
    private LocalDateTime processedTime;
    private String status;
    private String ownership;
    private Long paymentOrderId;
    private String errorCode;
    private String errorMessage;
}
