package com.folypay.risk.core.strategy;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.rule.ConditionCanonicalizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * 在发布前校验策略 DAG，并生成不可变运行对象和规范化制品哈希。
 */
@Component
public final class StrategyCompiler {

    private static final Comparator<StrategyNode> NODE_ORDER = Comparator.comparing(StrategyNode::nodeId);
    private static final Comparator<StrategyEdge> EDGE_ORDER = Comparator
        .comparing(StrategyEdge::fromNodeId)
        .thenComparing(StrategyEdge::toNodeId);

    private final JsonMapper jsonMapper;

    /** 离线算法测试使用的独立 JSON 编解码器。 */
    public StrategyCompiler() {
        this(JsonMapper.builder().build());
    }

    /** 生产环境复用模块统一 JSON 编解码器。 */
    @Autowired
    public StrategyCompiler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * 校验并编译策略定义。
     *
     * @param definition 策略 DAG 定义
     * @return 不可变编译策略
     */
    public CompiledStrategy compile(StrategyDefinition definition) {
        if (definition == null) {
            throw new StrategyValidationException("策略定义不能为 null");
        }
        String strategyId = requireText(definition.strategyId(), "策略标识");
        String version = requireText(definition.version(), "策略版本");
        String entryNodeId = requireText(definition.entryNodeId(), "策略入口节点");
        Map<String, StrategyNode> nodes = validateNodes(definition.nodes());
        if (!nodes.containsKey(entryNodeId)) {
            throw new StrategyValidationException("策略入口节点不存在: " + entryNodeId);
        }
        List<StrategyEdge> edges = validateEdges(definition.edges(), nodes);
        Map<String, List<StrategyEdge>> outgoing = buildOutgoing(nodes.keySet(), edges);
        List<String> topologicalOrder = topologicalSort(nodes.keySet(), outgoing);
        validateReachability(entryNodeId, nodes.keySet(), outgoing);

        List<StrategyNode> canonicalNodes = new ArrayList<>(nodes.values());
        canonicalNodes.sort(NODE_ORDER);
        List<StrategyEdge> canonicalEdges = new ArrayList<>(edges);
        canonicalEdges.sort(EDGE_ORDER);
        String normalizedContent = normalizedContent(strategyId, version, entryNodeId,
            canonicalNodes, canonicalEdges);
        String artifactHash = EncryptUtils.encryptBySha256(normalizedContent);
        return new CompiledStrategy(strategyId, version, entryNodeId, canonicalNodes, canonicalEdges,
            topologicalOrder, outgoing, normalizedContent, artifactHash);
    }

    private Map<String, StrategyNode> validateNodes(List<StrategyNode> definitions) {
        if (definitions == null || definitions.isEmpty()) {
            throw new StrategyValidationException("策略至少需要一个节点");
        }
        Map<String, StrategyNode> result = new TreeMap<>();
        for (StrategyNode definition : definitions) {
            if (definition == null) {
                throw new StrategyValidationException("策略节点不能为 null");
            }
            String nodeId = requireText(definition.nodeId(), "策略节点标识");
            String nodeType = StrategyNodeType.from(definition.nodeType()).name();
            StrategyNode normalized = new StrategyNode(nodeId, nodeType, definition.configuration());
            if (result.putIfAbsent(nodeId, normalized) != null) {
                throw new StrategyValidationException("策略节点标识重复: " + nodeId);
            }
        }
        return result;
    }

    private List<StrategyEdge> validateEdges(List<StrategyEdge> definitions,
                                             Map<String, StrategyNode> nodes) {
        if (definitions == null || definitions.isEmpty()) {
            return List.of();
        }
        List<StrategyEdge> result = new ArrayList<>(definitions.size());
        Set<EdgeKey> uniqueEdges = new HashSet<>();
        for (StrategyEdge definition : definitions) {
            if (definition == null) {
                throw new StrategyValidationException("策略边不能为 null");
            }
            String fromNodeId = requireText(definition.fromNodeId(), "边的上游节点");
            String toNodeId = requireText(definition.toNodeId(), "边的下游节点");
            if (!nodes.containsKey(fromNodeId)) {
                throw new StrategyValidationException("边引用了未知上游节点: " + fromNodeId);
            }
            if (!nodes.containsKey(toNodeId)) {
                throw new StrategyValidationException("边引用了未知下游节点: " + toNodeId);
            }
            EdgeKey key = new EdgeKey(fromNodeId, toNodeId);
            if (!uniqueEdges.add(key)) {
                throw new StrategyValidationException("策略边重复: " + fromNodeId + " -> " + toNodeId);
            }
            result.add(new StrategyEdge(fromNodeId, toNodeId, definition.condition()));
        }
        return result;
    }

    private Map<String, List<StrategyEdge>> buildOutgoing(Set<String> nodeIds, List<StrategyEdge> edges) {
        Map<String, List<StrategyEdge>> mutable = new TreeMap<>();
        nodeIds.forEach(nodeId -> mutable.put(nodeId, new ArrayList<>()));
        for (StrategyEdge edge : edges) {
            mutable.get(edge.fromNodeId()).add(edge);
        }
        Map<String, List<StrategyEdge>> result = new TreeMap<>();
        mutable.forEach((nodeId, outgoingEdges) -> {
            outgoingEdges.sort(EDGE_ORDER);
            result.put(nodeId, Collections.unmodifiableList(outgoingEdges));
        });
        return Collections.unmodifiableMap(result);
    }

    private List<String> topologicalSort(Set<String> nodeIds, Map<String, List<StrategyEdge>> outgoing) {
        Map<String, Integer> inDegrees = new HashMap<>();
        nodeIds.forEach(nodeId -> inDegrees.put(nodeId, 0));
        outgoing.values().forEach(edges -> edges.forEach(edge ->
            inDegrees.compute(edge.toNodeId(), (ignored, degree) -> degree + 1)));

        TreeSet<String> ready = new TreeSet<>();
        inDegrees.forEach((nodeId, degree) -> {
            if (degree == 0) {
                ready.add(nodeId);
            }
        });
        List<String> result = new ArrayList<>(nodeIds.size());
        while (!ready.isEmpty()) {
            String nodeId = ready.pollFirst();
            result.add(nodeId);
            for (StrategyEdge edge : outgoing.get(nodeId)) {
                String target = edge.toNodeId();
                int degree = inDegrees.compute(target, (ignored, value) -> value - 1);
                if (degree == 0) {
                    ready.add(target);
                }
            }
        }
        if (result.size() != nodeIds.size()) {
            TreeSet<String> cyclicNodes = new TreeSet<>(nodeIds);
            cyclicNodes.removeAll(result);
            throw new StrategyValidationException("策略 DAG 存在循环依赖，涉及节点: " + cyclicNodes);
        }
        return Collections.unmodifiableList(result);
    }

    private void validateReachability(String entryNodeId, Set<String> nodeIds,
                                      Map<String, List<StrategyEdge>> outgoing) {
        Set<String> reachable = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>();
        reachable.add(entryNodeId);
        pending.add(entryNodeId);
        while (!pending.isEmpty()) {
            for (StrategyEdge edge : outgoing.get(pending.removeFirst())) {
                if (reachable.add(edge.toNodeId())) {
                    pending.addLast(edge.toNodeId());
                }
            }
        }
        if (reachable.size() != nodeIds.size()) {
            TreeSet<String> isolatedNodes = new TreeSet<>(nodeIds);
            isolatedNodes.removeAll(reachable);
            throw new StrategyValidationException("策略 DAG 存在孤立或不可达节点: " + isolatedNodes);
        }
    }

    private String normalizedContent(String strategyId, String version, String entryNodeId,
                                     List<StrategyNode> nodes, List<StrategyEdge> edges) {
        Map<String, Object> canonical = new TreeMap<>();
        canonical.put("strategyId", strategyId);
        canonical.put("version", version);
        canonical.put("entryNodeId", entryNodeId);
        List<Object> canonicalNodes = new ArrayList<>(nodes.size());
        for (StrategyNode node : nodes) {
            Map<String, Object> item = new TreeMap<>();
            item.put("nodeId", node.nodeId());
            item.put("nodeType", node.nodeType());
            item.put("configuration", canonicalConfiguration(node.configuration()));
            canonicalNodes.add(item);
        }
        canonical.put("nodes", canonicalNodes);
        List<Object> canonicalEdges = new ArrayList<>(edges.size());
        for (StrategyEdge edge : edges) {
            Map<String, Object> item = new TreeMap<>();
            item.put("fromNodeId", edge.fromNodeId());
            item.put("toNodeId", edge.toNodeId());
            item.put("condition", edge.condition() == null ? null
                : ConditionCanonicalizer.canonicalize(edge.condition()));
            canonicalEdges.add(item);
        }
        canonical.put("edges", canonicalEdges);
        return jsonMapper.writeValueAsString(canonical);
    }

    private Object canonicalConfiguration(Object value) {
        if (value instanceof BigDecimal decimal) {
            BigDecimal normalized = decimal.stripTrailingZeros();
            return normalized.scale() < 0 ? normalized.setScale(0) : normalized;
        }
        if (value instanceof BigInteger integer) {
            return integer;
        }
        if (value instanceof TemporalAccessor || value instanceof Enum<?>) {
            return value.toString();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new TreeMap<>();
            map.forEach((key, nestedValue) -> result.put(key.toString(), canonicalConfiguration(nestedValue)));
            return result;
        }
        if (value instanceof List<?> list) {
            List<Object> result = new ArrayList<>(list.size());
            list.forEach(item -> result.add(canonicalConfiguration(item)));
            return result;
        }
        return value;
    }

    private String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new StrategyValidationException(fieldName + "不能为空");
        }
        return value.trim();
    }

    private record EdgeKey(String fromNodeId, String toNodeId) {
    }
}
