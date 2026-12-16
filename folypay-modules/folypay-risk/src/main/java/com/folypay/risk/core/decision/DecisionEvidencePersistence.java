package com.folypay.risk.core.decision;

/**
 * 决策证据持久化端口，保存当前技术尝试的请求、变量、规则、模型、节点和 Outbox。
 */
public interface DecisionEvidencePersistence {

    /**
     * 保存本次技术尝试的必要执行留痕。
     *
     * @param context 已完成裁决的决策上下文
     */
    void persist(DecisionContext context);
}
