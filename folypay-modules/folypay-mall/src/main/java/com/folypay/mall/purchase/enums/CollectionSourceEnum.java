package com.folypay.mall.purchase.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 全款收款来源，和流水方式不是同一个维度。 */
@Getter
@AllArgsConstructor
public enum CollectionSourceEnum {
    OFFLINE("OFFLINE", "门店线下"),
    ONLINE("ONLINE", "线上支付");

    private final String code;
    private final String label;
}
