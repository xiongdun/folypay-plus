package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 名单记录状态。
 */
@Getter
@AllArgsConstructor
public enum RiskListEntryStatus {

    /** 有效 */
    ACTIVE("ACTIVE"),
    /** 停用 */
    INACTIVE("INACTIVE"),
    /** 失效 */
    EXPIRED("EXPIRED");

    private final String code;
}
