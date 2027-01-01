package com.folypay.risk.core.strategy;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 可写入 Redis 的不可变编译策略快照。快照不含数据库连接或运行态对象，可在其他实例直接恢复。
 *
 * @param strategyId         策略编码
 * @param version            策略版本
 * @param entryNodeId        入口节点
 * @param nodes              规范排序后的节点
 * @param edges              规范排序后的边快照，条件使用受限 JSON 文档保存
 * @param topologicalOrder   确定性拓扑顺序
 * @param subStrategies      固定版本子策略快照
 * @param normalizedContent  规范化内容
 * @param artifactHash       规范化内容 SHA-256
 * @param stages             有序阶段声明，空表示未声明阶段的历史单阶段策略
 */
public record CompiledStrategySnapshot(
    String strategyId,
    String version,
    String entryNodeId,
    List<StrategyNode> nodes,
    List<Edge> edges,
    List<String> topologicalOrder,
    Map<String, CompiledStrategySnapshot> subStrategies,
    String normalizedContent,
    String artifactHash,
    List<StrategyStage> stages
) {

    public CompiledStrategySnapshot {
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        edges = edges == null ? List.of() : List.copyOf(edges);
        topologicalOrder = topologicalOrder == null ? List.of() : List.copyOf(topologicalOrder);
        subStrategies = subStrategies == null ? Map.of() : Map.copyOf(new TreeMap<>(subStrategies));
        stages = stages == null ? List.of() : List.copyOf(stages);
    }

    /**
     * 兼容未携带阶段声明的历史快照结构。
     */
    public CompiledStrategySnapshot(String strategyId, String version, String entryNodeId,
                                    List<StrategyNode> nodes, List<Edge> edges, List<String> topologicalOrder,
                                    Map<String, CompiledStrategySnapshot> subStrategies,
                                    String normalizedContent, String artifactHash) {
        this(strategyId, version, entryNodeId, nodes, edges, topologicalOrder, subStrategies,
            normalizedContent, artifactHash, List.of());
    }

    /**
     * 可序列化的边快照，条件不直接暴露为多态 Java 接口。
     *
     * @param fromNodeId 上游节点标识
     * @param toNodeId   下游节点标识
     * @param condition  规范化条件文档，null 表示无条件路由
     */
    public record Edge(String fromNodeId, String toNodeId, Map<String, Object> condition) {
    }
}
