package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 风险决策处理状态。
 */
@Getter
@AllArgsConstructor
public enum ProcessStatus {

    /** 待处理 */
    PENDING("PENDING", "待处理"),
    /** 处理中 */
    PROCESSING("PROCESSING", "处理中"),
    /** 等待必要数据 */
    WAITING_DATA("WAITING_DATA", "等待必要数据"),
    /** 处理成功 */
    SUCCESS("SUCCESS", "处理成功"),
    /** 技术处理失败 */
    FAIL("FAIL", "技术处理失败");

    /** 状态编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
