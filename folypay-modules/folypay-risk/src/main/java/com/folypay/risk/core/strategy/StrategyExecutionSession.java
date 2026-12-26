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
    private final StrategyRouteContext routeContext;
    private final Long experimentId;
    private final String experimentGroup;
    private final StrategyExecutor executor = new StrategyExecutor();

    StrategyExecutionSession(StrategyRuntimeRelease champion, StrategyRuntimeRelease primary,
                             List<StrategyRuntimeRelease> shadows) {
        this(champion, primary, shadows, null, null, null);
    }

    StrategyExecutionSession(StrategyRuntimeRelease champion, StrategyRuntimeRelease primary,
                             List<StrategyRuntimeRelease> shadows, StrategyRouteContext routeContext,
                             Long experimentId, String experimentGroup) {
        this.champion = champion;
        this.primary = primary;
        this.shadows = List.copyOf(shadows);
        this.routeContext = routeContext;
        this.experimentId = experimentId;
        this.experimentGroup = experimentGroup;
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

    /** 本次决策固定的路由快照。 */
    public StrategyRouteContext routeContext() {
        return routeContext;
    }

    /** 命中的实验ID；未命中实验时为 null。 */
    public Long experimentId() {
        return experimentId;
    }

    /** 实验分组：命中挑战者为 CHALLENGER，未命中时为 null。 */
    public String experimentGroup() {
        return experimentGroup;
    }

    public Long championReleaseId() {
        return champion.releaseId();
    }

    StrategyRuntimeRelease championRelease() {
        return champion;
    }

    List<StrategyRuntimeRelease> shadowReleases() {
        return shadows;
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
            try {
                StrategyRunResult result = execute(shadow, variables);
                shadowResults.add(new StrategyShadowResult(result,
                    !result.executedNodeIds().equals(championResult.executedNodeIds()), false,
                    null, null, routeContext, championResult.executedNodeIds()));
            } catch (RuntimeException exception) {
                StrategyRunResult failed = new StrategyRunResult(shadow.releaseId(), shadow.strategyVersionId(),
                    shadow.strategyVersion(), shadow.artifactHash(), shadow.releaseMode(), List.of());
                String scope = "releaseId=" + shadow.releaseId() + ",strategyVersionId="
                    + shadow.strategyVersionId() + ",strategyVersion=" + shadow.strategyVersion();
                shadowResults.add(StrategyShadowResult.failed(failed, exception.getMessage(), scope, routeContext,
                    championResult.executedNodeIds()));
            }
        }
        return new StrategyExecutionResult(primaryResult, shadowResults);
    }

    private StrategyRunResult execute(StrategyRuntimeRelease release, Map<String, ?> variables) {
        return new StrategyRunResult(release.releaseId(), release.strategyVersionId(), release.strategyVersion(),
            release.artifactHash(), release.releaseMode(),
            executor.execute(release.compiledStrategy(), variables));
    }
}
