package com.folypay.mall.purchase.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 销售流程的客户明确入口。 */
@Getter
@AllArgsConstructor
public enum PurchaseEntryTypeEnum {
    APPOINTMENT_VISIT("APPOINTMENT_VISIT", "预约到店"),
    BUY_IN_STORE("BUY_IN_STORE", "到店购买");

    private final String code;
    private final String label;

    public static PurchaseEntryTypeEnum of(String code) {
        for (PurchaseEntryTypeEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
