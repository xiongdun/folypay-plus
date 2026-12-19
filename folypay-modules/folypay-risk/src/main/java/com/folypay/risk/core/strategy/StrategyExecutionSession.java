package com.folypay.risk.core.strategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 决策开始时固定发布和编译对象的执行会话；后续发布切换不会改变本会话。
 */
public final class StrategyExecutionSession {

    private final StrategyRuntimeRelease champion;
    private final StrategyRuntimeRelease primary;
    private final List<StrategyRuntimeRelease> shadows;
    private final StrategyExecutor executor = new StrategyExecutor();

    StrategyExecutionSession(StrategyRuntimeRelease champion, StrategyRuntimeRelease primary,
                             List<StrategyRuntimeRelease> shadows) {
        this.champion = champion;
        this.primary = primary;
        this.shadows = List.copyOf(shadows);
    }

    /** 本次决策开始即固定的在线执行发布ID。 */
    public Long releaseId() {
        return primary.releaseId();
    }

    /** 本次决策开始即固定的策略版本ID。 */
    public Long strategyVersionId() {
        return primary.strategyVersionId();
    }

    /** 本次决策开始即固定的策略版本号。 */
    public String strategyVersion() {
        return primary.strategyVersion();
    }

    /** 本次决策开始即固定的编译制品哈希。 */
    public String artifactHash() {
        return primary.artifactHash();
    }

    /** 本次决策固定使用的不可变编译策略。 */
    public CompiledStrategy compiledStrategy() {
        return primary.compiledStrategy();
    }

    /**
     * 使用固定变量快照执行，不再查询或解析当前发布指针。
     *
     * @param variables 单次决策固定变量快照
     * @return 主结果及影子差异
     */
    public StrategyExecutionResult execute(Map<String, ?> variables) {
        StrategyRunResult primaryResult = execute(primary, variables);
        StrategyRunResult championResult = primary.releaseId().equals(champion.releaseId())
            ? primaryResult : execute(champion, variables);
        List<StrategyShadowResult> shadowResults = new ArrayList<>(shadows.size());
        for (StrategyRuntimeRelease shadow : shadows) {
            StrategyRunResult result = execute(shadow, variables);
            shadowResults.add(new StrategyShadowResult(result,
                !result.executedNodeIds().equals(championResult.executedNodeIds())));
        }
        return new StrategyExecutionResult(primaryResult, shadowResults);
    }

    private StrategyRunResult execute(StrategyRuntimeRelease release, Map<String, ?> variables) {
        return new StrategyRunResult(release.releaseId(), release.strategyVersionId(), release.strategyVersion(),
            release.artifactHash(), release.releaseMode(),
            executor.execute(release.compiledStrategy(), variables));
    }
}
