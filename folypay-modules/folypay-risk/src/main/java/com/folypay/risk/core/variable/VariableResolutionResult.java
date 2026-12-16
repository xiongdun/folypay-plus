package com.folypay.risk.core.variable;

import java.util.List;
import java.util.Map;

/**
 * 一组变量的有序解析结果。
 *
 * @param values 按变量编码索引的完整快照
 * @param executionOrder 实际拓扑执行顺序
 */
public record VariableResolutionResult(Map<String, ResolvedVariable> values, List<String> executionOrder) {
    public VariableResolutionResult {
        values = Map.copyOf(values);
        executionOrder = List.copyOf(executionOrder);
    }
}
