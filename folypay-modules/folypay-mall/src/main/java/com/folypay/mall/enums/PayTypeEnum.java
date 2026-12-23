package com.folypay.mall.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单支付方式
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum PayTypeEnum {

    /** 到店付款(现金) */
    CASH_ON_PICKUP("CASH_ON_PICKUP", "到店付款"),
    /** 全款(线上或线下收款由独立收款事实记录) */
    FULL("FULL", "全款"),
    /** 分期(授信后分期还款) */
    INSTALLMENT("INSTALLMENT", "分期");

    /** 支付方式编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
