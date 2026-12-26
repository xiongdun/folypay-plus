package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 风险变量缺失原因；真实零值不属于缺失。
 */
@Getter
@AllArgsConstructor
public enum MissingReason {

    /** 无缺失 */
    NONE("NONE", "无缺失"),
    /** 尚未采集 */
    NOT_COLLECTED("NOT_COLLECTED", "未采集"),
    /** 缺少有效授权 */
    NO_AUTH("NO_AUTH", "授权缺失"),
    /** 当前场景不适用 */
    NOT_APPLICABLE("NOT_APPLICABLE", "不适用"),
    /** 数据源超时 */
    TIMEOUT("TIMEOUT", "数据源超时"),
    /** 数据获取失败 */
    FETCH_ERROR("FETCH_ERROR", "获取失败"),
    /** 数据源不可用 */
    SOURCE_UNAVAILABLE("SOURCE_UNAVAILABLE", "数据源不可用"),
    /** 外部数据预算或配额已超限，本次未发起调用 */
    BUDGET_EXCEEDED("BUDGET_EXCEEDED", "外部数据预算超限");

    /** 原因编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
