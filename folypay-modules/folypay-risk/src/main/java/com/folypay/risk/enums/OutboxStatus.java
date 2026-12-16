package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Outbox 事件发布状态。
 */
@Getter
@AllArgsConstructor
public enum OutboxStatus {

    /** 待发布 */
    PENDING("PENDING", "待发布"),
    /** 发布中 */
    SENDING("SENDING", "发布中"),
    /** 发布成功 */
    SUCCESS("SUCCESS", "发布成功"),
    /** 发布失败 */
    FAIL("FAIL", "发布失败"),
    /** 死信 */
    DEAD("DEAD", "死信");

    /** 状态编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
