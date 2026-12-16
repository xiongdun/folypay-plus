package com.folypay.risk.core.variable;

import com.folypay.risk.domain.RiskVariableLineage;
import com.folypay.risk.enums.VariableSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 变量解析编排器，先校验血缘无环，再按稳定拓扑顺序执行。
 */
public final class VariableResolutionEngine {

    private final Map<VariableSource, VariableResolver> resolvers;
    private final VariableDependencyValidator dependencyValidator;

    public VariableResolutionEngine(Collection<VariableResolver> resolvers) {
        this(resolvers, new VariableDependencyValidator());
    }

    public VariableResolutionEngine(Collection<VariableResolver> resolvers,
                                    VariableDependencyValidator dependencyValidator) {
        this.resolvers = new EnumMap<>(VariableSource.class);
        for (VariableResolver resolver : resolvers) {
            if (this.resolvers.putIfAbsent(resolver.source(), resolver) != null) {
                throw new IllegalArgumentException("重复变量解析器: " + resolver.source());
            }
        }
        this.dependencyValidator = dependencyValidator;
    }

    public VariableResolutionResult resolve(Collection<VariableDefinition> definitions,
                                            VariableResolutionContext context) {
        Map<String, VariableDefinition> byCode = new LinkedHashMap<>();
        for (VariableDefinition definition : definitions) {
            if (byCode.putIfAbsent(definition.variableCode(), definition) != null) {
                throw new VariableResolutionException("变量编码重复: " + definition.variableCode());
            }
        }
        validateDependencies(byCode);
        List<VariableDefinition> ordered = topologicalOrder(byCode);
        Map<String, ResolvedVariable> values = new LinkedHashMap<>();
        List<String> executionOrder = new ArrayList<>(ordered.size());
        for (VariableDefinition definition : ordered) {
            VariableResolver resolver = resolvers.get(definition.source());
            if (resolver == null) {
                throw new VariableResolutionException("未配置变量解析器: " + definition.source());
            }
            values.put(definition.variableCode(), resolver.resolve(definition, context, values));
            executionOrder.add(definition.variableCode());
        }
        return new VariableResolutionResult(values, executionOrder);
    }

    private void validateDependencies(Map<String, VariableDefinition> definitions) {
        List<RiskVariableLineage> lineages = new ArrayList<>();
        for (VariableDefinition definition : definitions.values()) {
            for (String dependency : definition.dependencies()) {
                if (!definitions.containsKey(dependency)) {
                    throw new VariableResolutionException("变量依赖未包含在固定变量集中: "
                        + definition.variableCode() + " -> " + dependency);
                }
                RiskVariableLineage lineage = new RiskVariableLineage();
                lineage.setSourceType("VARIABLE");
                lineage.setSourceCode(dependency);
                lineage.setTargetType("VARIABLE");
                lineage.setTargetCode(definition.variableCode());
                lineages.add(lineage);
            }
        }
        dependencyValidator.assertAcyclic(lineages);
    }

    private List<VariableDefinition> topologicalOrder(Map<String, VariableDefinition> definitions) {
        Map<String, Integer> indegree = new LinkedHashMap<>();
        Map<String, List<String>> downstream = new LinkedHashMap<>();
        for (VariableDefinition definition : definitions.values()) {
            indegree.put(definition.variableCode(), definition.dependencies().size());
            for (String dependency : definition.dependencies()) {
                downstream.computeIfAbsent(dependency, ignored -> new ArrayList<>()).add(definition.variableCode());
            }
        }
        Deque<String> ready = new ArrayDeque<>();
        indegree.forEach((code, count) -> {
            if (count == 0) {
                ready.addLast(code);
            }
        });
        List<VariableDefinition> ordered = new ArrayList<>(definitions.size());
        while (!ready.isEmpty()) {
            String code = ready.removeFirst();
            ordered.add(definitions.get(code));
            for (String target : downstream.getOrDefault(code, List.of())) {
                int remaining = indegree.compute(target, (ignored, count) -> count - 1);
                if (remaining == 0) {
                    ready.addLast(target);
                }
            }
        }
        if (ordered.size() != definitions.size()) {
            throw new VariableResolutionException("变量依赖存在循环，无法确定执行顺序");
        }
        return ordered;
    }
}
