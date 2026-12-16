package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 收入与负债类型
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum FinanceTypeEnum {

    /** 收入 */
    INCOME("INCOME", "收入"),
    /** 负债 */
    OBLIGATION("OBLIGATION", "负债");

    /** 状态编码 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
