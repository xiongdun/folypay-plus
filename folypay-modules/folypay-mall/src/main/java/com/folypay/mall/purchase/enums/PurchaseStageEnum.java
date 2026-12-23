package com.folypay.mall.purchase.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 销售流程的粗粒度展示阶段，不表示授信、收款或放款真相。 */
@Getter
@AllArgsConstructor
public enum PurchaseStageEnum {
    INTENT("INTENT", "意向中"),
    AT_STORE("AT_STORE", "已到店"),
    IN_TRADE("IN_TRADE", "成交处理中"),
    EXCEPTION("EXCEPTION", "异常待处理");

    private final String code;
    private final String label;
}
