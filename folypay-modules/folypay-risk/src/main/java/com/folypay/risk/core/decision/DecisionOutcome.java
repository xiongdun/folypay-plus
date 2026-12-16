package com.folypay.risk.core.decision;

/**
 * 决策内核输出，包含业务路由及非业务终态。
 */
public enum DecisionOutcome {
    PASS,
    REJECT,
    MANUAL,
    SUPPLEMENT,
    WAITING_DATA,
    FAIL
}
