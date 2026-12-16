package com.folypay.risk.core.strategy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 待编译的策略 DAG 定义。
 *
 * @param strategyId  策略标识
 * @param version     策略版本
 * @param entryNodeId 唯一入口节点标识
 * @param nodes       节点定义
 * @param edges       有向边定义
 */
public record StrategyDefinition(String strategyId, String version, String entryNodeId,
                                 List<StrategyNode> nodes, List<StrategyEdge> edges) {

    public StrategyDefinition {
        nodes = nodes == null ? null : Collections.unmodifiableList(new ArrayList<>(nodes));
        edges = edges == null ? null : Collections.unmodifiableList(new ArrayList<>(edges));
    }
}
