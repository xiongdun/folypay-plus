package com.folypay.credit.core.payment;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 渠道对账快照的一笔标准化记录，保留原始状态但不记录完整敏感账号。 */
@Data
public class PaymentSettlementRecord {
    private String channelTradeNo;
    private String merchantOrderNo;
    private String businessRequestNo;
    private String merchantId;
    private String channel;
    private String status;
    private BigDecimal amount;
    private BigDecimal receivedAmount;
    private String currency;
    private LocalDateTime occurredAt;
    private LocalDateTime finalTime;
    private String originalStatus;
}
