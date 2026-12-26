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
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

    /**
     * 在不改变拓扑顺序与结果确定性的前提下，并行执行同层独立的外部/离线数据源变量。
     *
     * @param definitions 固定变量定义
     * @param context     决策时点与主体上下文
     * @param maxThreads  最大并发线程数
     * @return 与顺序解析一致的解析结果与执行顺序
     */
    public VariableResolutionResult resolveParallel(Collection<VariableDefinition> definitions,
                                                    VariableResolutionContext context, int maxThreads) {
        Map<String, VariableDefinition> byCode = new LinkedHashMap<>();
        for (VariableDefinition definition : definitions) {
            if (byCode.putIfAbsent(definition.variableCode(), definition) != null) {
                throw new VariableResolutionException("变量编码重复: " + definition.variableCode());
            }
        }
        validateDependencies(byCode);
        List<VariableDefinition> ordered = topologicalOrder(byCode);
        List<List<VariableDefinition>> levels = topologicalLevels(ordered, byCode);
        Map<String, ResolvedVariable> values = new LinkedHashMap<>();
        List<String> executionOrder = new ArrayList<>(ordered.size());
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Math.min(maxThreads, 4)),
            runnable -> {
                Thread thread = new Thread(runnable, "risk-variable-resolve");
                thread.setDaemon(true);
                return thread;
            });
        try {
            for (List<VariableDefinition> level : levels) {
                List<VariableDefinition> parallel = level.stream().filter(this::parallelCandidate).toList();
                Map<String, ResolvedVariable> resolvedLevel = new LinkedHashMap<>();
                if (parallel.size() > 1) {
                    Map<String, ResolvedVariable> dependencyView = Map.copyOf(values);
                    List<Callable<Map.Entry<String, ResolvedVariable>>> tasks = new ArrayList<>();
                    for (VariableDefinition definition : parallel) {
                        Callable<Map.Entry<String, ResolvedVariable>> task = () -> Map.entry(
                            definition.variableCode(), resolveOne(definition, context, dependencyView));
                        tasks.add(task);
                    }
                    List<Future<Map.Entry<String, ResolvedVariable>>> futures;
                    try {
                        futures = pool.invokeAll(tasks);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new VariableResolutionException("并行变量解析被中断", exception);
                    }
                    for (Future<Map.Entry<String, ResolvedVariable>> future : futures) {
                        try {
                            Map.Entry<String, ResolvedVariable> entry = future.get();
                            resolvedLevel.put(entry.getKey(), entry.getValue());
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            throw new VariableResolutionException("并行变量解析被中断", exception);
                        } catch (ExecutionException exception) {
                            Throwable cause = exception.getCause();
                            if (cause instanceof VariableResolutionException resolutionException) {
                                throw resolutionException;
                            }
                            if (cause instanceof RuntimeException runtimeException) {
                                throw runtimeException;
                            }
                            throw new VariableResolutionException("并行变量解析失败", cause);
                        }
                    }
                }
                for (VariableDefinition definition : level) {
                    ResolvedVariable resolved = parallel.size() > 1 && resolvedLevel.containsKey(definition.variableCode())
                        ? resolvedLevel.get(definition.variableCode())
                        : resolveOne(definition, context, values);
                    values.put(definition.variableCode(), resolved);
                    executionOrder.add(definition.variableCode());
                }
            }
        } finally {
            pool.shutdownNow();
        }
        return new VariableResolutionResult(values, executionOrder);
    }

    private ResolvedVariable resolveOne(VariableDefinition definition, VariableResolutionContext context,
                                        Map<String, ResolvedVariable> resolved) {
        VariableResolver resolver = resolvers.get(definition.source());
        if (resolver == null) {
            throw new VariableResolutionException("未配置变量解析器: " + definition.source());
        }
        return resolver.resolve(definition, context, resolved);
    }

    private boolean parallelCandidate(VariableDefinition definition) {
        return definition.source() == VariableSource.EXTERNAL || definition.source() == VariableSource.OFFLINE;
    }

    private List<List<VariableDefinition>> topologicalLevels(List<VariableDefinition> ordered,
                                                             Map<String, VariableDefinition> byCode) {
        Map<String, Integer> levelByCode = new LinkedHashMap<>();
        int maximumLevel = 0;
        for (VariableDefinition definition : ordered) {
            int level = 0;
            for (String dependency : definition.dependencies()) {
                level = Math.max(level, levelByCode.getOrDefault(dependency, 0) + 1);
            }
            levelByCode.put(definition.variableCode(), level);
            maximumLevel = Math.max(maximumLevel, level);
        }
        List<List<VariableDefinition>> levels = new ArrayList<>(maximumLevel + 1);
        for (int index = 0; index <= maximumLevel; index++) {
            levels.add(new ArrayList<>());
        }
        for (VariableDefinition definition : ordered) {
            levels.get(levelByCode.get(definition.variableCode())).add(byCode.get(definition.variableCode()));
        }
        return levels;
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
