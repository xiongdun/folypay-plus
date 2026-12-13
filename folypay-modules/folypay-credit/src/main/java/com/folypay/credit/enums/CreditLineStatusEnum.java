package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 额度状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum CreditLineStatusEnum {

    /** 正常 */
    NORMAL("NORMAL", "正常"),
    /** 冻结 */
    FROZEN("FROZEN", "冻结"),
    /** 到期 */
    EXPIRED("EXPIRED", "到期"),
    /** 销户 */
    CLOSED("CLOSED", "销户");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
