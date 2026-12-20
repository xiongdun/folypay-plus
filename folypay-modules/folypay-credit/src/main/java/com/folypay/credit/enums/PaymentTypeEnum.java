package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 统一支付交易业务类型；业务请求号只在同一类型内唯一。 */
@Getter
@AllArgsConstructor
public enum PaymentTypeEnum {
    DOWN_PAYMENT("DOWN_PAYMENT", "首付"),
    DISBURSEMENT("DISBURSEMENT", "放款"),
    REPAYMENT("REPAYMENT", "还款");

    private final String code;
    private final String label;

    public static PaymentTypeEnum require(String value) {
        for (PaymentTypeEnum item : values()) {
            if (item.code.equals(value)) {
                return item;
            }
        }
        throw new IllegalArgumentException("不支持的支付业务类型");
    }
}
