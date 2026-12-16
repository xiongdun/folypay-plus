package com.folypay.risk.core.strategy;

import com.folypay.risk.core.rule.ConditionEvaluator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 按拓扑顺序执行已编译 DAG 的条件路由；各业务节点的处理器由上层决策链负责。
 */
public final class StrategyExecutor {

    private final ConditionEvaluator conditionEvaluator = new ConditionEvaluator();

    /**
     * 计算本次变量快照下可达的节点。仅评估上游可达的边，支持条件分支与 DAG 汇聚。
     *
     * @param strategy  已编译策略
     * @param variables 固定变量快照
     * @return 按拓扑顺序排列的可达节点标识
     */
    public List<String> execute(CompiledStrategy strategy, Map<String, ?> variables) {
        if (strategy == null) {
            throw new StrategyValidationException("已编译策略不能为 null");
        }
        Map<String, ?> context = variables == null ? Map.of() : variables;
        Set<String> reachable = new HashSet<>();
        reachable.add(strategy.entryNodeId());
        List<String> executed = new ArrayList<>();
        for (String nodeId : strategy.topologicalOrder()) {
            if (!reachable.contains(nodeId)) {
                continue;
            }
            executed.add(nodeId);
            for (StrategyEdge edge : strategy.outgoingEdges(nodeId)) {
                if (edge.condition() == null || conditionEvaluator.evaluate(edge.condition(), context)) {
                    reachable.add(edge.toNodeId());
                }
            }
        }
        return List.copyOf(executed);
    }
}
