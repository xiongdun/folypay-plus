package com.folypay.risk.core.decision;

/**
 * 决策技术主链执行端口。
 */
public interface DecisionChainExecutor {

    String CHAIN_ID = "risk_decision_chain";

    /**
     * 执行固定技术主链。
     *
     * @param context 单次决策上下文
     */
    void execute(DecisionContext context);
}
