package org.dromara.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 还款方式
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum RepayMethodEnum {

    /** 等额本息 */
    EQUAL_INSTALLMENT("EQUAL_INSTALLMENT", "等额本息"),
    /** 等额本金 */
    EQUAL_PRINCIPAL("EQUAL_PRINCIPAL", "等额本金"),
    /** 先息后本 */
    INTEREST_FIRST("INTEREST_FIRST", "先息后本"),
    /** 随借随还 */
    DAILY("DAILY", "随借随还");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
