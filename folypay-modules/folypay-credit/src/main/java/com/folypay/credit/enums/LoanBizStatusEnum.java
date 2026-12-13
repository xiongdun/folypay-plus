package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用信业务状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum LoanBizStatusEnum {

    /** 申请中 */
    APPLYING("APPLYING", "申请中"),
    /** 已拒绝 */
    REJECTED("REJECTED", "已拒绝"),
    /** 待放款 */
    TO_DISBURSE("TO_DISBURSE", "待放款"),
    /** 已放款 */
    DISBURSED("DISBURSED", "已放款"),
    /** 还款中 */
    REPAYING("REPAYING", "还款中"),
    /** 已结清 */
    SETTLED("SETTLED", "已结清"),
    /** 已失效 */
    INVALID("INVALID", "已失效");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}
