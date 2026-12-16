package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 风险处置执行状态。
 */
@Getter
@AllArgsConstructor
public enum ActionStatus {

    /** 待执行 */
    PENDING("PENDING", "待执行"),
    /** 执行中 */
    EXECUTING("EXECUTING", "执行中"),
    /** 执行成功 */
    SUCCESS("SUCCESS", "执行成功"),
    /** 执行失败 */
    FAILED("FAILED", "执行失败"),
    /** 待人工处理 */
    MANUAL("MANUAL", "待人工处理"),
    /** 已取消 */
    CANCELED("CANCELED", "已取消");

    /** 状态编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
