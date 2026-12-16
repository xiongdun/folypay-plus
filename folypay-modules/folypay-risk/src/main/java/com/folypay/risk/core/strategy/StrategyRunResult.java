package com.folypay.risk.core.strategy;

import java.util.List;

/**
 * 固定发布及编译版本的实际执行结果。
 */
public record StrategyRunResult(Long releaseId, Long strategyVersionId, String strategyVersion,
                                String artifactHash, String releaseMode, List<String> executedNodeIds) {

    public StrategyRunResult {
        executedNodeIds = List.copyOf(executedNodeIds);
    }
}
