package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 风险决策场景。
 */
@Getter
@AllArgsConstructor
public enum Scene {

    /** 授信 */
    CREDIT("CREDIT", "授信"),
    /** 用信 */
    LOAN("LOAN", "用信"),
    /** 额度调整 */
    LIMIT_ADJUST("LIMIT_ADJUST", "额度调整"),
    /** 贷后风险 */
    POSTLOAN("POSTLOAN", "贷后风险"),
    /** 反欺诈 */
    FRAUD("FRAUD", "反欺诈");

    /** 场景编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
