package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用信合同状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum LoanContractStatusEnum {

    /** 生效 */
    EFFECTIVE("EFFECTIVE", "生效"),
    /** 还款中 */
    REPAYING("REPAYING", "还款中"),
    /** 结清 */
    SETTLED("SETTLED", "结清"),
    /** 提前结清 */
    EARLY_SETTLED("EARLY_SETTLED", "提前结清"),
    /** 逾期 */
    OVERDUE("OVERDUE", "逾期"),
    /** 终止 */
    TERMINATED("TERMINATED", "终止");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
