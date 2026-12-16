package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 策略或模型发布状态。
 */
@Getter
@AllArgsConstructor
public enum ReleaseStatus {

    /** 待生效 */
    PENDING("PENDING", "待生效"),
    /** 生效 */
    ACTIVE("ACTIVE", "生效"),
    /** 暂停 */
    PAUSED("PAUSED", "暂停"),
    /** 停止 */
    STOPPED("STOPPED", "停止"),
    /** 已回滚 */
    ROLLED_BACK("ROLLED_BACK", "已回滚"),
    /** 已结束 */
    FINISHED("FINISHED", "已结束");

    /** 状态编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
