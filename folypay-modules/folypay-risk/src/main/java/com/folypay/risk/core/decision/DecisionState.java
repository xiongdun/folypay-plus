package com.folypay.risk.core.decision;

/**
 * 决策处理状态、业务结果和最终标记的不可变组合。
 */
public record DecisionState(String processStatus, String riskResult, String finalFlag) {
}
