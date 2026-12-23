package com.folypay.credit.core.payment;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 原始报文验签成功后解析的渠道通知快照。 */
@Data
public class PaymentCallbackEnvelope {
    private String eventId;
    private String nonce;
    private String channel;
    private String merchantId;
    private String callbackVersion;
    private String eventType;
    private String merchantOrderNo;
    private String channelTradeNo;
    private String businessRequestNo;
    private String billNo;
    private String rawStatus;
    private String rawChannelStatus;
    private BigDecimal amount;
    private BigDecimal receivedAmount;
    private BigDecimal feeAmount;
    private BigDecimal taxAmount;
    private String currency;
    private String payUrl;
    private String paymentInstruction;
    private String referenceNo;
    private LocalDateTime validUntil;
    private LocalDateTime eventTime;
    private LocalDateTime finalTime;
    private String failureCode;
    private String failureMessage;
    private String payloadHash;
    private String signatureHash;
    private byte[] rawBody;
}
