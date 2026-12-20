package com.folypay.credit.domain.bo;

import lombok.Data;

import java.time.LocalDate;

/** 每日对账范围：渠道、商户、批准业务日/时区与交易类型。 */
@Data
public class PaymentReconcileBo {
    private String channel;
    private String merchantId;
    private LocalDate businessDate;
    private String timezone;
    private String paymentType;
}
