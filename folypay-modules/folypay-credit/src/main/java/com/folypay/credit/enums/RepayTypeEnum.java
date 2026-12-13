package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 还款类型
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum RepayTypeEnum {

    /** 按期还款 */
    NORMAL("NORMAL", "按期还款"),
    /** 部分提前 */
    PARTIAL("PARTIAL", "部分提前"),
    /** 提前结清 */
    EARLY("EARLY", "提前结清"),
    /** 逾期还款 */
    OVERDUE("OVERDUE", "逾期还款");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
