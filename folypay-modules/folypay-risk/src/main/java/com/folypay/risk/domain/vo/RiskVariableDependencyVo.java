package com.folypay.risk.domain.vo;

/**
 * 受变量变更影响的下游对象及固定版本。
 */
public record RiskVariableDependencyVo(String objectType, String objectCode, String objectVersion) {
}
