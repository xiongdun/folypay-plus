package com.folypay.risk.core.strategy;

import com.folypay.risk.core.rule.Condition;

/**
 * 策略 DAG 有向边；null 条件表示无条件路由。
 *
 * @param fromNodeId 上游节点标识
 * @param toNodeId   下游节点标识
 * @param condition  路由条件
 */
public record StrategyEdge(String fromNodeId, String toNodeId, Condition condition) {

    /**
     * 创建无条件有向边。
     *
     * @param fromNodeId 上游节点标识
     * @param toNodeId   下游节点标识
     * @return 有向边
     */
    public static StrategyEdge between(String fromNodeId, String toNodeId) {
        return new StrategyEdge(fromNodeId, toNodeId, null);
    }
}
