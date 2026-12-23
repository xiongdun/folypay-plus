package com.folypay.credit.core.payment;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 已由支付应用服务验证并固定归属的渠道调用参数。 */
@Data
public class PaymentChannelRequest {
    private String provider;
    private String channel;
    private String merchantId;
    private String paymentNo;
    private String paymentType;
    private String businessRequestNo;
    private String businessNo;
    private BigDecimal amount;
    private String currency;
    private String requestNo;
    private String channelTradeNo;
    private String referenceNo;
    private String customerId;
    private Integer periodNo;
    private LocalDateTime occurredAt;
    /** 仅运行时传给渠道，不进入日志、Outbox 或原文持久化。 */
    private String settlementClabe;
}
