package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 最终结论标记，仅通过或拒绝可以成为最终业务结论。
 */
@Getter
@AllArgsConstructor
public enum FinalFlag {

    /** 最终结论 */
    Y("Y", "是"),
    /** 非最终结论 */
    N("N", "否");

    /** 标记编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
