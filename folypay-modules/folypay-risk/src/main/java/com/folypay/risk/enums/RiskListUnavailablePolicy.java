package com.folypay.risk.enums;

/**
 * 名单不可用时的调用策略。
 */
public enum RiskListUnavailablePolicy {

    /** 抛出明确异常，由决策链进入失败或等待路径 */
    FAIL_FAST,
    /** 返回带降级编码的空命中结果，不得解释为真实未命中 */
    DEGRADE
}
