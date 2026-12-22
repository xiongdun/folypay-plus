package com.folypay.mall.purchase.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 到店核验方式；第一版只启用员工核验。 */
@Getter
@AllArgsConstructor
public enum ArrivalMethodEnum {
    STAFF_CODE("STAFF_CODE", "员工核验客户到店码"),
    SELF_SCAN("SELF_SCAN", "客户扫描门店码");

    private final String code;
    private final String label;
}
