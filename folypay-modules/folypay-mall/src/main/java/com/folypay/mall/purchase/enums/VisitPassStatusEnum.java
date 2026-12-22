package com.folypay.mall.purchase.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 一次性到店凭证状态。 */
@Getter
@AllArgsConstructor
public enum VisitPassStatusEnum {
    ACTIVE("ACTIVE", "有效"),
    CONSUMED("CONSUMED", "已核验"),
    SUPERSEDED("SUPERSEDED", "已替换");

    private final String code;
    private final String label;
}
