package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 担保人授权状态
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum GuarantorConsentStatusEnum {

    /** 已授权 */
    AUTHORIZED("AUTHORIZED", "已授权"),
    /** 待补授权 */
    PENDING("PENDING", "待补授权");

    /** 状态编码 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
