package com.folypay.risk.core.variable;

/**
 * 离在线差异样本明细。
 */
public record VariableDifference(String sampleId, Object onlineValue, Object offlineValue, String reason) {
}
