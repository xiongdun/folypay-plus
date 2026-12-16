package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 人工复审任务状态。
 */
@Getter
@AllArgsConstructor
public enum ReviewStatus {

    /** 待领取 */
    PENDING("PENDING", "待领取"),
    /** 已领取 */
    CLAIMED("CLAIMED", "已领取"),
    /** 复审中 */
    IN_REVIEW("IN_REVIEW", "复审中"),
    /** 等待补件 */
    WAITING_SUPPLEMENT("WAITING_SUPPLEMENT", "等待补件"),
    /** 待双人复核 */
    PENDING_SECOND_REVIEW("PENDING_SECOND_REVIEW", "待双人复核"),
    /** 已通过 */
    APPROVED("APPROVED", "已通过"),
    /** 已拒绝 */
    REJECTED("REJECTED", "已拒绝"),
    /** 已关闭 */
    CLOSED("CLOSED", "已关闭"),
    /** 已超时 */
    TIMEOUT("TIMEOUT", "已超时");

    /** 状态编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
