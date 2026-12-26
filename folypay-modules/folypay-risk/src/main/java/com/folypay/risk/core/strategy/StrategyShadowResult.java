package com.folypay.risk.core.strategy;

import java.util.List;

/**
 * 影子执行结果及其与当前冠军的差异；不参与在线主结论。
 */
public record StrategyShadowResult(StrategyRunResult result, boolean differentFromChampion, boolean failed,
                                   String failureReason, String impactScope, StrategyRouteContext routeContext,
                                   List<String> championNodeIds) {

    public StrategyShadowResult {
        championNodeIds = championNodeIds == null ? List.of() : List.copyOf(championNodeIds);
    }

    public StrategyShadowResult(StrategyRunResult result, boolean differentFromChampion) {
        this(result, differentFromChampion, false, null, null, null, List.of());
    }

    public static StrategyShadowResult failed(StrategyRunResult result, String failureReason, String impactScope,
                                              StrategyRouteContext routeContext, List<String> championNodeIds) {
        return new StrategyShadowResult(result, false, true, failureReason, impactScope, routeContext,
            championNodeIds);
    }
}
