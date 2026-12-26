package com.folypay.risk.core.strategy;

/**
 * 已固定版本的子策略定义。
 *
 * @param referenceKey 用于循环检测的稳定引用键，例如策略编码:版本号或版本ID
 * @param definition   子策略待编译定义
 */
public record ResolvedSubStrategy(String referenceKey, StrategyDefinition definition) {

    public ResolvedSubStrategy {
        if (referenceKey == null || referenceKey.isBlank()) {
            throw new StrategyValidationException("子策略引用键不能为空");
        }
        if (definition == null) {
            throw new StrategyValidationException("子策略定义不能为空: " + referenceKey);
        }
    }
}
