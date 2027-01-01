package com.folypay.risk.core.strategy;

import com.folypay.risk.core.rule.ConditionCanonicalizer;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 已完成静态校验的不可变策略运行对象。
 */
public final class CompiledStrategy {

    private final String strategyId;
    private final String version;
    private final String entryNodeId;
    private final List<StrategyNode> nodes;
    private final List<StrategyEdge> edges;
    private final List<String> topologicalOrder;
    private final Map<String, StrategyNode> nodesById;
    private final Map<String, List<StrategyEdge>> outgoingEdges;
    private final Map<String, CompiledStrategy> subStrategies;
    private final List<StrategyStage> stages;
    private final String normalizedContent;
    private final String artifactHash;

    CompiledStrategy(String strategyId, String version, String entryNodeId,
                     List<StrategyNode> nodes, List<StrategyEdge> edges, List<String> topologicalOrder,
                     Map<String, List<StrategyEdge>> outgoingEdges,
                     Map<String, CompiledStrategy> subStrategies,
                     String normalizedContent, String artifactHash,
                     List<StrategyStage> stages) {
        this.strategyId = strategyId;
        this.version = version;
        this.entryNodeId = entryNodeId;
        this.nodes = List.copyOf(nodes);
        this.edges = List.copyOf(edges);
        this.topologicalOrder = List.copyOf(topologicalOrder);
        this.outgoingEdges = outgoingEdges;
        this.subStrategies = subStrategies == null ? Map.of() : Map.copyOf(subStrategies);
        this.stages = stages == null ? List.of() : List.copyOf(stages);
        this.normalizedContent = normalizedContent;
        this.artifactHash = artifactHash;
        Map<String, StrategyNode> nodeIndex = new TreeMap<>();
        nodes.forEach(node -> nodeIndex.put(node.nodeId(), node));
        this.nodesById = Map.copyOf(nodeIndex);
    }

    public String strategyId() {
        return strategyId;
    }

    public String version() {
        return version;
    }

    public String entryNodeId() {
        return entryNodeId;
    }

    /**
     * 返回按节点标识排序的不可变节点列表。
     *
     * @return 节点列表
     */
    public List<StrategyNode> nodes() {
        return nodes;
    }

    /**
     * 返回按上游、下游标识排序的不可变边列表。
     *
     * @return 边列表
     */
    public List<StrategyEdge> edges() {
        return edges;
    }

    /**
     * 返回确定性的拓扑执行顺序。
     *
     * @return 节点标识的拓扑顺序
     */
    public List<String> topologicalOrder() {
        return topologicalOrder;
    }

    /**
     * 返回规范化 JSON 内容。
     *
     * @return 用于计算制品哈希的内容
     */
    public String normalizedContent() {
        return normalizedContent;
    }

    /**
     * 返回规范化内容的 SHA-256 小写十六进制值。
     *
     * @return 64 位制品哈希
     */
    public String artifactHash() {
        return artifactHash;
    }

    /** 返回有序阶段声明；空表示未声明阶段的历史单阶段策略。 */
    public List<StrategyStage> stages() {
        return stages;
    }

    /** 是否声明了多阶段执行语义。 */
    public boolean staged() {
        return !stages.isEmpty();
    }

    /** 按编码读取阶段声明。 */
    public StrategyStage stage(String code) {
        if (code == null) {
            return null;
        }
        for (StrategyStage stage : stages) {
            if (stage.code().equals(code)) {
                return stage;
            }
        }
        return null;
    }

    /** 按标识读取不可变节点定义。 */
    public StrategyNode node(String nodeId) {
        return nodesById.get(nodeId);
    }

    List<StrategyEdge> outgoingEdges(String nodeId) {
        return outgoingEdges.get(nodeId);
    }

    /** 读取编译期固定的子策略版本。 */
    public CompiledStrategy subStrategy(String nodeId) {
        return subStrategies.get(nodeId);
    }

    /** 返回按节点标识固定的子策略版本集合。 */
    public Map<String, CompiledStrategy> subStrategies() {
        return subStrategies;
    }

    /**
     * 生成可跨实例共享的不可变编译快照。
     *
     * @return 完整编译策略快照
     */
    public CompiledStrategySnapshot snapshot() {
        Map<String, CompiledStrategySnapshot> subSnapshots = new TreeMap<>();
        subStrategies.forEach((nodeId, compiled) -> subSnapshots.put(nodeId, compiled.snapshot()));
        List<CompiledStrategySnapshot.Edge> edgeSnapshots = edges.stream()
            .map(edge -> new CompiledStrategySnapshot.Edge(edge.fromNodeId(), edge.toNodeId(),
                edge.condition() == null ? null : ConditionCanonicalizer.canonicalize(edge.condition())))
            .toList();
        return new CompiledStrategySnapshot(strategyId, version, entryNodeId, nodes, edgeSnapshots,
            topologicalOrder, subSnapshots, normalizedContent, artifactHash, stages);
    }
}
