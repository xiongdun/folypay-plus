package com.folypay.risk.core.strategy;

/**
 * 影子执行结果及其与当前冠军的差异；不参与在线主结论。
 */
public record StrategyShadowResult(StrategyRunResult result, boolean differentFromChampion) {
}
