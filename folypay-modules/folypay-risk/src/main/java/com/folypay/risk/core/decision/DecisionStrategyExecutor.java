package com.folypay.risk.core.decision;

/** 在线或显式测试模式的策略执行端口。 */
public interface DecisionStrategyExecutor {

    /** 执行当前上下文固定的策略并生成真实风险建议。 */
    void execute(DecisionContext context);
}
