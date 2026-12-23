package com.folypay.credit.core.payment;

import lombok.Data;

import java.time.LocalDate;

/** 按商户、业务日、业务时区和交易类型拉取渠道对账快照的只读请求。 */
@Data
public class PaymentSettlementRequest {
    private String provider;
    private String channel;
    private String merchantId;
    private String paymentType;
    private LocalDate businessDate;
    private String timezone;
}
