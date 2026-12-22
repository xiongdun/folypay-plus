package com.folypay.mall.purchase.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 销售流程生命周期，WON/CLOSED 为不可逆终态。 */
@Getter
@AllArgsConstructor
public enum PurchaseLifecycleStatusEnum {
    ACTIVE("ACTIVE", "处理中"),
    WON("WON", "成交完成"),
    CLOSED("CLOSED", "关闭");

    private final String code;
    private final String label;
}
