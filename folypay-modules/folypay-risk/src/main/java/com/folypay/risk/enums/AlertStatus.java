package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 风险预警状态。
 */
@Getter
@AllArgsConstructor
public enum AlertStatus {

    /** 已打开 */
    OPEN("OPEN", "已打开"),
    /** 已升级 */
    ESCALATED("ESCALATED", "已升级"),
    /** 已降级 */
    DOWNGRADED("DOWNGRADED", "已降级"),
    /** 已关闭 */
    CLOSED("CLOSED", "已关闭");

    /** 状态编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
