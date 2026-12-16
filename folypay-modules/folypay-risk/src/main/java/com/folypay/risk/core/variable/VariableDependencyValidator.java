package com.folypay.risk.core.variable;

import com.folypay.risk.domain.RiskVariableLineage;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 变量与模型计算依赖校验及下游血缘遍历。
 */
@Component
public class VariableDependencyValidator {

    private static final Set<String> CALCULATION_NODES = Set.of("VARIABLE", "MODEL");
    private static final Comparator<RiskVariableLineage> EDGE_ORDER = Comparator
        .comparing(RiskVariableLineage::getSourceType)
        .thenComparing(RiskVariableLineage::getSourceCode)
        .thenComparing(RiskVariableLineage::getTargetType)
        .thenComparing(RiskVariableLineage::getTargetCode)
        .thenComparing(RiskVariableLineage::getTargetVersion,
            Comparator.nullsFirst(Comparator.naturalOrder()));

    /**
     * 校验新增血缘不会形成变量或模型计算循环。
     */
    public void assertNoCycle(Collection<RiskVariableLineage> existing, RiskVariableLineage candidate) {
        List<RiskVariableLineage> graph = new ArrayList<>(existing == null ? List.of() : existing);
        graph.add(candidate);
        assertAcyclic(graph);
    }

    /**
     * 校验完整计算依赖图无环。
     */
    public void assertAcyclic(Collection<RiskVariableLineage> lineages) {
        Map<String, List<String>> outgoing = new TreeMap<>();
        if (lineages != null) {
            lineages.stream()
                .filter(this::isCalculationEdge)
                .sorted(EDGE_ORDER)
                .forEach(edge -> addEdge(outgoing, node(edge.getSourceType(), edge.getSourceCode()),
                    node(edge.getTargetType(), edge.getTargetCode())));
        }
        Map<String, Integer> states = new HashMap<>();
        Deque<String> path = new ArrayDeque<>();
        for (String node : outgoing.keySet()) {
            visit(node, outgoing, states, path);
        }
    }

    /**
     * 返回从指定变量出发的传递下游血缘，包含变量、策略、模型和变量集版本。
     */
    public List<RiskVariableLineage> downstream(Collection<RiskVariableLineage> lineages, String variableCode) {
        Map<String, List<RiskVariableLineage>> outgoing = new TreeMap<>();
        if (lineages != null) {
            lineages.stream().sorted(EDGE_ORDER).forEach(edge -> outgoing
                .computeIfAbsent(node(edge.getSourceType(), edge.getSourceCode()), ignored -> new ArrayList<>())
                .add(edge));
        }
        String start = node("VARIABLE", variableCode);
        Set<String> visitedNodes = new HashSet<>();
        Set<String> visitedEdges = new HashSet<>();
        List<RiskVariableLineage> result = new ArrayList<>();
        Deque<String> pending = new ArrayDeque<>();
        pending.add(start);
        visitedNodes.add(start);
        while (!pending.isEmpty()) {
            for (RiskVariableLineage edge : outgoing.getOrDefault(pending.removeFirst(), List.of())) {
                String edgeKey = edgeKey(edge);
                if (visitedEdges.add(edgeKey)) {
                    result.add(edge);
                }
                String target = node(edge.getTargetType(), edge.getTargetCode());
                if (visitedNodes.add(target)) {
                    pending.addLast(target);
                }
            }
        }
        return List.copyOf(result);
    }

    private void visit(String current, Map<String, List<String>> outgoing, Map<String, Integer> states,
                       Deque<String> path) {
        int state = states.getOrDefault(current, 0);
        if (state == 2) {
            return;
        }
        if (state == 1) {
            List<String> snapshot = new ArrayList<>(path);
            int cycleStart = snapshot.indexOf(current);
            List<String> cycle = new ArrayList<>(snapshot.subList(cycleStart, snapshot.size()));
            cycle.add(current);
            throw new VariableDependencyException(cycle);
        }
        states.put(current, 1);
        path.addLast(current);
        for (String target : new LinkedHashSet<>(outgoing.getOrDefault(current, List.of()))) {
            visit(target, outgoing, states, path);
        }
        path.removeLast();
        states.put(current, 2);
    }

    private boolean isCalculationEdge(RiskVariableLineage edge) {
        return CALCULATION_NODES.contains(edge.getSourceType()) && CALCULATION_NODES.contains(edge.getTargetType());
    }

    private void addEdge(Map<String, List<String>> outgoing, String source, String target) {
        outgoing.computeIfAbsent(source, ignored -> new ArrayList<>());
        if (!outgoing.get(source).contains(target)) {
            outgoing.get(source).add(target);
        }
        outgoing.computeIfAbsent(target, ignored -> new ArrayList<>());
    }

    private String edgeKey(RiskVariableLineage edge) {
        return edge.getSourceType() + ':' + edge.getSourceCode() + ':' + edge.getSourceVersion() + "->"
            + edge.getTargetType() + ':' + edge.getTargetCode() + ':' + edge.getTargetVersion();
    }

    private String node(String type, String code) {
        return type + ':' + code;
    }
}
