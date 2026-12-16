package com.folypay.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 风险变量来源类型。
 */
@Getter
@AllArgsConstructor
public enum VariableSource {

    /** 请求上下文 */
    CONTEXT("CONTEXT", "上下文"),
    /** 派生计算 */
    DERIVED("DERIVED", "派生"),
    /** 外部数据源 */
    EXTERNAL("EXTERNAL", "外部"),
    /** Redis 近线状态 */
    REDIS("REDIS", "Redis"),
    /** 离线数据 */
    OFFLINE("OFFLINE", "离线"),
    /** 模型输出 */
    MODEL("MODEL", "模型");

    /** 来源编码，与数据库及字典值一致 */
    private final String code;
    /** 中文描述 */
    private final String label;
}
