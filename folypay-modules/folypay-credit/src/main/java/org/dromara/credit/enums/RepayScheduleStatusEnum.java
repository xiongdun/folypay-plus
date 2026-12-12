package org.dromara.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 还款计划状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum RepayScheduleStatusEnum {

    /** 未到期 */
    NOT_DUE("NOT_DUE", "未到期"),
    /** 待还款 */
    DUE("DUE", "待还款"),
    /** 部分还款 */
    PARTIAL("PARTIAL", "部分还款"),
    /** 已还清 */
    PAID("PAID", "已还清"),
    /** 逾期 */
    OVERDUE("OVERDUE", "逾期");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
