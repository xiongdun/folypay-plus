package com.folypay.risk.core.strategy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * 已批准历史样本，保存固定变量快照和原版本执行结果。
 *
 * @param sampleId         样本标识
 * @param variables        历史固定变量快照
 * @param expectedNodeIds  原版本按拓扑顺序执行的节点
 */
public record StrategyRegressionSample(
    @NotBlank(message = "历史样本标识不能为空") String sampleId,
    @NotNull(message = "历史样本变量不能为空") Map<String, Object> variables,
    @NotNull(message = "历史样本原执行结果不能为空") List<String> expectedNodeIds) {

    public StrategyRegressionSample {
        variables = variables == null ? null : Map.copyOf(variables);
        expectedNodeIds = expectedNodeIds == null ? null : List.copyOf(expectedNodeIds);
    }
}
