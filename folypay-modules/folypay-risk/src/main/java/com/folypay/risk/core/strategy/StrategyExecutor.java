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
        if (strategy.staged()) {
            List<String> staged = new ArrayList<>();
            for (int index = 0; index < strategy.stages().size(); index++) {
                StrategyStage stage = strategy.stages().get(index);
                staged.addAll(executeStage(strategy, stage, index == 0, context));
            }
            return List.copyOf(staged);
        }
        return executeStage(strategy, null, true, context);
    }

    /**
     * 计算单个阶段内变量可达的节点；阶段间不产生变量路由，门控由决策执行器处理。
     *
     * @param strategy  已编译策略
     * @param stage     阶段声明，空表示历史单阶段策略
     * @param first     是否首阶段
     * @param context   固定变量快照
     * @return 按拓扑顺序排列的阶段内可达节点标识
     */
    public List<String> executeStage(CompiledStrategy strategy, StrategyStage stage, boolean first,
                                     Map<String, ?> context) {
        if (strategy == null) {
            throw new StrategyValidationException("已编译策略不能为 null");
        }
        Map<String, ?> variables = context == null ? Map.of() : context;
        Set<String> reachable = new HashSet<>();
        if (stage == null) {
            reachable.add(strategy.entryNodeId());
        } else if (first) {
            reachable.add(strategy.entryNodeId());
        } else {
            Set<String> members = new HashSet<>();
            for (StrategyNode node : strategy.nodes()) {
                if (stage.code().equals(node.stage())) {
                    members.add(node.nodeId());
                }
            }
            Set<String> hasIncoming = new HashSet<>();
            for (StrategyEdge edge : strategy.edges()) {
                if (members.contains(edge.fromNodeId()) && members.contains(edge.toNodeId())) {
                    hasIncoming.add(edge.toNodeId());
                }
            }
            for (String member : members) {
                if (!hasIncoming.contains(member)) {
                    reachable.add(member);
                }
            }
        }
        List<String> executed = new ArrayList<>();
        for (String nodeId : strategy.topologicalOrder()) {
            StrategyNode node = strategy.node(nodeId);
            if (stage != null && (node == null || !stage.code().equals(node.stage()))) {
                continue;
            }
            if (!reachable.contains(nodeId)) {
                continue;
            }
            executed.add(nodeId);
            for (StrategyEdge edge : strategy.outgoingEdges(nodeId)) {
                if (stage != null) {
                    StrategyNode target = strategy.node(edge.toNodeId());
                    if (target == null || !stage.code().equals(target.stage())) {
                        continue;
                    }
                }
                if (edge.condition() == null || conditionEvaluator.evaluate(edge.condition(), variables)) {
                    reachable.add(edge.toNodeId());
                }
            }
        }
        return List.copyOf(executed);
    }
}
