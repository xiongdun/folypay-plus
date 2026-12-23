package com.folypay.mall.purchase.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 全款退款冲正状态。 */
@Getter
@AllArgsConstructor
public enum RefundStatusEnum {
    REGISTERED("REGISTERED", "待确认或提交"),
    PROCESSING("PROCESSING", "处理中"),
    SUCCESS("SUCCESS", "退款成功"),
    FAILED("FAILED", "退款失败"),
    CANCELLED("CANCELLED", "已作废");

    private final String code;
    private final String label;
}
