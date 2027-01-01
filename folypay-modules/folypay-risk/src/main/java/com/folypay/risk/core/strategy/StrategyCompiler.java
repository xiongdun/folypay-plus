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

    /** 默认允许的最大子策略嵌套深度。 */
    public static final int DEFAULT_MAX_SUB_STRATEGY_DEPTH = 5;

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
        return compile(definition, null, DEFAULT_MAX_SUB_STRATEGY_DEPTH);
    }

    /**
     * 编译策略并按固定版本解析子策略，校验循环依赖与最大嵌套深度。
     *
     * @param definition 策略 DAG 定义
     * @param resolver   外部固定版本子策略解析器，可空
     * @param maxDepth   最大子策略嵌套深度
     * @return 不可变编译策略
     */
    public CompiledStrategy compile(StrategyDefinition definition, SubStrategyResolver resolver, int maxDepth) {
        if (maxDepth < 0) {
            throw new StrategyValidationException("子策略最大嵌套深度不能为负数");
        }
        List<String> path = new ArrayList<>();
        return compile(definition, resolver, maxDepth, path, 0);
    }

    /**
     * 从共享缓存快照恢复已编译策略，不重新访问数据库或执行编译流程。
     * 恢复时重新核对结构、拓扑关系、规范化内容和制品哈希，损坏快照会被拒绝。
     *
     * @param snapshot 编译快照
     * @return 不可变编译策略
     */
    public CompiledStrategy restore(CompiledStrategySnapshot snapshot) {
        if (snapshot == null) {
            throw new StrategyValidationException("策略编译快照不能为空");
        }
        String strategyId = requireText(snapshot.strategyId(), "策略标识");
        String version = requireText(snapshot.version(), "策略版本");
        String entryNodeId = requireText(snapshot.entryNodeId(), "策略入口节点");
        Map<String, StrategyNode> normalizedNodes = validateNodes(snapshot.nodes());
        if (!normalizedNodes.containsKey(entryNodeId)) {
            throw new StrategyValidationException("策略入口节点不存在: " + entryNodeId);
        }
        StrategyDefinitionCodec snapshotCodec = new StrategyDefinitionCodec(jsonMapper);
        List<StrategyEdge> snapshotEdges = snapshot.edges().stream()
            .map(edge -> new StrategyEdge(edge.fromNodeId(), edge.toNodeId(),
                edge.condition() == null ? null : snapshotCodec.parseCondition(edge.condition())))
            .toList();
        List<StrategyEdge> normalizedEdges = validateEdges(snapshotEdges, normalizedNodes);
        List<StrategyStage> stages = snapshot.stages() == null ? List.of() : snapshot.stages();
        validateStages(stages, normalizedNodes, normalizedEdges, entryNodeId);
        Map<String, List<StrategyEdge>> outgoing = buildOutgoing(normalizedNodes.keySet(), normalizedEdges);
        List<String> topologicalOrder = topologicalSort(normalizedNodes.keySet(), outgoing);
        validateReachability(entryNodeId, normalizedNodes, outgoing, stages);
        List<StrategyNode> canonicalNodes = new ArrayList<>(normalizedNodes.values());
        canonicalNodes.sort(NODE_ORDER);
        List<StrategyEdge> canonicalEdges = new ArrayList<>(normalizedEdges);
        canonicalEdges.sort(EDGE_ORDER);
        Map<String, CompiledStrategySnapshot> snapshots = snapshot.subStrategies() == null
            ? Map.of() : snapshot.subStrategies();
        Map<String, CompiledStrategy> subStrategies = new TreeMap<>();
        for (StrategyNode node : canonicalNodes) {
            if ("SUB_STRATEGY".equals(node.nodeType())) {
                CompiledStrategySnapshot child = snapshots.get(node.nodeId());
                if (child == null) {
                    throw new StrategyValidationException("策略编译快照缺少子策略: " + node.nodeId());
                }
                subStrategies.put(node.nodeId(), restore(child));
            }
        }
        if (subStrategies.size() != snapshots.size()) {
            throw new StrategyValidationException("策略编译快照包含未绑定节点的子策略");
        }
        String normalizedContent = normalizedContent(strategyId, version, entryNodeId, canonicalNodes,
            canonicalEdges, subStrategies, stages);
        String artifactHash = EncryptUtils.encryptBySha256(normalizedContent);
        if (!normalizedContent.equals(snapshot.normalizedContent()) || !artifactHash.equals(snapshot.artifactHash())) {
            throw new StrategyValidationException("策略编译快照内容与冻结制品哈希不一致");
        }
        return new CompiledStrategy(strategyId, version, entryNodeId, canonicalNodes, canonicalEdges,
            topologicalOrder, outgoing, subStrategies, normalizedContent, artifactHash, stages);
    }

    private CompiledStrategy compile(StrategyDefinition definition, SubStrategyResolver resolver,
                                     int maxDepth, List<String> path, int depth) {
        if (definition == null) {
            throw new StrategyValidationException("策略定义不能为 null");
        }
        String strategyId = requireText(definition.strategyId(), "策略标识");
        String version = requireText(definition.version(), "策略版本");
        String entryNodeId = requireText(definition.entryNodeId(), "策略入口节点");
        String referenceKey = strategyId + ":" + version;
        if (path.contains(referenceKey)) {
            List<String> cycle = new ArrayList<>(path);
            cycle.add(referenceKey);
            throw new StrategyValidationException("策略子策略循环依赖: " + String.join(" -> ", cycle));
        }
        if (depth > maxDepth) {
            List<String> chain = new ArrayList<>(path);
            chain.add(referenceKey);
            throw new StrategyValidationException("策略子策略超过最大嵌套深度(" + maxDepth + "): "
                + String.join(" -> ", chain));
        }
        path.add(referenceKey);
        try {
            Map<String, StrategyNode> nodes = validateNodes(definition.nodes());
            if (!nodes.containsKey(entryNodeId)) {
                throw new StrategyValidationException("策略入口节点不存在: " + entryNodeId);
            }
            List<StrategyEdge> edges = validateEdges(definition.edges(), nodes);
            List<StrategyStage> stages = definition.stages() == null ? List.of() : definition.stages();
            validateStages(stages, nodes, edges, entryNodeId);
            Map<String, List<StrategyEdge>> outgoing = buildOutgoing(nodes.keySet(), edges);
            List<String> topologicalOrder = topologicalSort(nodes.keySet(), outgoing);
            validateReachability(entryNodeId, nodes, outgoing, stages);

            List<StrategyNode> canonicalNodes = new ArrayList<>(nodes.values());
            canonicalNodes.sort(NODE_ORDER);
            List<StrategyEdge> canonicalEdges = new ArrayList<>(edges);
            canonicalEdges.sort(EDGE_ORDER);
            Map<String, CompiledStrategy> subStrategies = new TreeMap<>();
            for (StrategyNode node : canonicalNodes) {
                if ("SUB_STRATEGY".equals(node.nodeType())) {
                    ResolvedSubStrategy resolved = resolveSubStrategy(node, resolver);
                    if (resolved == null) {
                        throw new StrategyValidationException("子策略节点必须固定引用已发布版本: " + node.nodeId());
                    }
                    subStrategies.put(node.nodeId(), compile(resolved.definition(), resolver, maxDepth,
                        path, depth + 1));
                }
                if ("DECISION_TREE".equals(node.nodeType())) {
                    validateDecisionTree(node);
                }
            }
            String normalizedContent = normalizedContent(strategyId, version, entryNodeId,
                canonicalNodes, canonicalEdges, subStrategies, stages);
            String artifactHash = EncryptUtils.encryptBySha256(normalizedContent);
            return new CompiledStrategy(strategyId, version, entryNodeId, canonicalNodes, canonicalEdges,
                topologicalOrder, outgoing, subStrategies, normalizedContent, artifactHash, stages);
        } finally {
            path.removeLast();
        }
    }

    private ResolvedSubStrategy resolveSubStrategy(StrategyNode node, SubStrategyResolver resolver) {
        Map<String, Object> configuration = node.configuration();
        Object inline = configuration.get("definition") != null ? configuration.get("definition")
            : configuration.get("subStrategy");
        if (inline != null) {
            StrategyDefinition definition;
            if (inline instanceof String content) {
                definition = new StrategyDefinitionCodec(jsonMapper).parse(content);
            } else {
                definition = new StrategyDefinitionCodec(jsonMapper).parse(jsonMapper.writeValueAsString(inline));
            }
            return new ResolvedSubStrategy(definition.strategyId() + ":" + definition.version(), definition);
        }
        if (resolver == null) {
            throw new StrategyValidationException("子策略节点必须固定引用已发布版本或内联定义: " + node.nodeId());
        }
        ResolvedSubStrategy resolved = resolver.resolve(node);
        if (resolved == null) {
            throw new StrategyValidationException("子策略节点引用的固定版本不存在: " + node.nodeId());
        }
        return resolved;
    }

    private void validateDecisionTree(StrategyNode node) {
        Map<String, Object> configuration = node.configuration();
        if (configuration.isEmpty()) {
            throw new StrategyValidationException("决策树节点配置不能为空: " + node.nodeId());
        }
        Object root = configuration.containsKey("root") ? configuration.get("root")
            : configuration.containsKey("rootNodeId") ? configuration.get("rootNodeId")
            : configuration.containsKey("entry") ? configuration.get("entry") : configuration;
        if (root == null) {
            throw new StrategyValidationException("决策树节点缺少根节点: " + node.nodeId());
        }
        if (root instanceof String reference) {
            Object nodes = configuration.get("nodes");
            if (!(nodes instanceof Map<?, ?> map) || !map.containsKey(reference)) {
                throw new StrategyValidationException("决策树根节点不存在: " + reference);
            }
        }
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
            StrategyNode normalized = new StrategyNode(nodeId, nodeType, definition.configuration(),
                definition.stage());
            validateNodeFailureConfig(nodeId, normalized.configuration());
            if (result.putIfAbsent(nodeId, normalized) != null) {
                throw new StrategyValidationException("策略节点标识重复: " + nodeId);
            }
        }
        return result;
    }

    private void validateNodeFailureConfig(String nodeId, Map<String, Object> configuration) {
        try {
            StrategyDegradePolicy.nodePath(configuration);
        } catch (StrategyValidationException exception) {
            throw new StrategyValidationException("节点 " + nodeId + " 降级配置非法: " + exception.getMessage(),
                exception);
        }
        Object timeout = configuration.get("timeoutMs") != null ? configuration.get("timeoutMs")
            : configuration.get("timeoutMillis");
        if (timeout != null) {
            try {
                if (new BigDecimal(timeout.toString()).signum() < 0) {
                    throw new StrategyValidationException("节点 " + nodeId + " 超时预算不能为负数");
                }
            } catch (NumberFormatException exception) {
                throw new StrategyValidationException("节点 " + nodeId + " 超时预算必须为数值", exception);
            }
        }
    }

    private static final Set<String> STAGE_VERDICTS = Set.of(
        "PASS", "MANUAL", "SUPPLEMENT", "WAITING_DATA", "REJECT");

    private void validateStages(List<StrategyStage> stages, Map<String, StrategyNode> nodes,
                                List<StrategyEdge> edges, String entryNodeId) {
        if (stages == null || stages.isEmpty()) {
            for (StrategyNode node : nodes.values()) {
                if (node.stage() != null) {
                    throw new StrategyValidationException("策略节点声明了阶段但策略未声明阶段列表: " + node.nodeId());
                }
            }
            return;
        }
        Set<String> codes = new HashSet<>();
        List<String> earlier = new ArrayList<>();
        for (StrategyStage stage : stages) {
            if (stage == null || stage.code() == null) {
                throw new StrategyValidationException("策略阶段编码不能为空");
            }
            String code = stage.code();
            if (!codes.add(code)) {
                throw new StrategyValidationException("策略阶段编码重复: " + code);
            }
            if (stage.hasGate()) {
                if (earlier.isEmpty()) {
                    throw new StrategyValidationException("首个策略阶段不允许声明进入门控: " + code);
                }
                if (!earlier.contains(stage.gateFromStage())) {
                    throw new StrategyValidationException("策略阶段门控只能引用更早阶段: " + code
                        + " -> " + stage.gateFromStage());
                }
                if (stage.allowedVerdicts().isEmpty()) {
                    throw new StrategyValidationException("策略阶段门控必须声明允许结论: " + code);
                }
                for (String verdict : stage.allowedVerdicts()) {
                    if (!STAGE_VERDICTS.contains(verdict)) {
                        throw new StrategyValidationException("策略阶段门控包含非法结论: " + verdict);
                    }
                }
            } else if (!earlier.isEmpty()) {
                throw new StrategyValidationException("非首个策略阶段必须声明进入门控: " + code);
            } else if (!stage.allowedVerdicts().isEmpty()) {
                throw new StrategyValidationException("无门控阶段不允许声明允许结论: " + code);
            }
            boolean hasNode = false;
            for (StrategyNode node : nodes.values()) {
                if (code.equals(node.stage())) {
                    hasNode = true;
                    break;
                }
            }
            if (!hasNode) {
                throw new StrategyValidationException("策略阶段没有归属节点: " + code);
            }
            earlier.add(code);
        }
        String firstCode = stages.getFirst().code();
        for (StrategyNode node : nodes.values()) {
            if (node.stage() == null) {
                throw new StrategyValidationException("策略声明阶段后节点必须归属阶段: " + node.nodeId());
            }
            if (!codes.contains(node.stage())) {
                throw new StrategyValidationException("策略节点归属未声明阶段: " + node.nodeId());
            }
        }
        if (!firstCode.equals(nodes.get(entryNodeId).stage())) {
            throw new StrategyValidationException("策略入口节点必须属于首个阶段: " + entryNodeId);
        }
        for (StrategyEdge edge : edges) {
            String fromStage = nodes.get(edge.fromNodeId()).stage();
            String toStage = nodes.get(edge.toNodeId()).stage();
            if (fromStage != null && toStage != null && !fromStage.equals(toStage)) {
                throw new StrategyValidationException("策略边不允许跨阶段: " + edge.fromNodeId()
                    + " -> " + edge.toNodeId());
            }
        }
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

    private void validateReachability(String entryNodeId, Map<String, StrategyNode> nodes,
                                      Map<String, List<StrategyEdge>> outgoing,
                                      List<StrategyStage> stages) {
        Set<String> nodeIds = nodes.keySet();
        if (stages == null || stages.isEmpty()) {
            Set<String> reachable = traverseReachable(Set.of(entryNodeId), nodeIds, outgoing);
            if (reachable.size() != nodeIds.size()) {
                TreeSet<String> isolatedNodes = new TreeSet<>(nodeIds);
                isolatedNodes.removeAll(reachable);
                throw new StrategyValidationException("策略 DAG 存在孤立或不可达节点: " + isolatedNodes);
            }
            return;
        }
        Map<String, Set<String>> stageNodes = new TreeMap<>();
        for (StrategyStage stage : stages) {
            stageNodes.put(stage.code(), new TreeSet<>());
        }
        for (StrategyNode node : nodes.values()) {
            stageNodes.get(node.stage()).add(node.nodeId());
        }
        for (StrategyStage stage : stages) {
            Set<String> members = stageNodes.get(stage.code());
            Set<String> roots;
            if (stage == stages.getFirst()) {
                roots = Set.of(entryNodeId);
            } else {
                roots = new TreeSet<>(members);
                for (StrategyEdge edge : outgoing.values().stream().flatMap(List::stream).toList()) {
                    if (members.contains(edge.fromNodeId()) && members.contains(edge.toNodeId())) {
                        roots.remove(edge.toNodeId());
                    }
                }
                if (roots.isEmpty()) {
                    throw new StrategyValidationException("策略阶段存在循环或缺少入口节点: " + stage.code());
                }
            }
            Set<String> reachable = traverseReachable(roots, members, outgoing);
            if (reachable.size() != members.size()) {
                TreeSet<String> isolated = new TreeSet<>(members);
                isolated.removeAll(reachable);
                throw new StrategyValidationException("策略 DAG 存在孤立或不可达节点: " + isolated);
            }
        }
    }

    private Set<String> traverseReachable(Set<String> starts, Set<String> allowedNodes,
                                          Map<String, List<StrategyEdge>> outgoing) {
        Set<String> reachable = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>();
        for (String start : starts) {
            if (allowedNodes.contains(start) && reachable.add(start)) {
                pending.addLast(start);
            }
        }
        while (!pending.isEmpty()) {
            for (StrategyEdge edge : outgoing.getOrDefault(pending.removeFirst(), List.of())) {
                if (allowedNodes.contains(edge.toNodeId()) && reachable.add(edge.toNodeId())) {
                    pending.addLast(edge.toNodeId());
                }
            }
        }
        return reachable;
    }

    private String normalizedContent(String strategyId, String version, String entryNodeId,
                                     List<StrategyNode> nodes, List<StrategyEdge> edges,
                                     Map<String, CompiledStrategy> subStrategies,
                                     List<StrategyStage> stages) {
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
            if (node.stage() != null) {
                item.put("stage", node.stage());
            }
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
        if (!subStrategies.isEmpty()) {
            Map<String, String> subHashes = new TreeMap<>();
            subStrategies.forEach((nodeId, compiled) -> subHashes.put(nodeId, compiled.artifactHash()));
            canonical.put("subStrategies", subHashes);
        }
        if (stages != null && !stages.isEmpty()) {
            List<Object> canonicalStages = new ArrayList<>(stages.size());
            for (StrategyStage stage : stages) {
                Map<String, Object> item = new TreeMap<>();
                item.put("code", stage.code());
                if (stage.hasGate()) {
                    item.put("gateFromStage", stage.gateFromStage());
                    item.put("allowedVerdicts", stage.allowedVerdicts());
                }
                canonicalStages.add(item);
            }
            canonical.put("stages", canonicalStages);
        }
        return jsonMapper.writeValueAsString(canonical);
    }

    private String normalizedContent(String strategyId, String version, String entryNodeId,
                                     List<StrategyNode> nodes, List<StrategyEdge> edges,
                                     Map<String, CompiledStrategy> subStrategies) {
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
        if (!subStrategies.isEmpty()) {
            Map<String, String> subHashes = new TreeMap<>();
            subStrategies.forEach((nodeId, compiled) -> subHashes.put(nodeId, compiled.artifactHash()));
            canonical.put("subStrategies", subHashes);
        }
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
