package com.folypay.risk.core.datasource;

/**
 * 数据源技术调用状态，不承载客户风险结论。
 */
public enum DataSourceResponseStatus {
    SUCCESS,
    TIMEOUT,
    FAIL,
    CIRCUIT_OPEN,
    BLOCKED
}
