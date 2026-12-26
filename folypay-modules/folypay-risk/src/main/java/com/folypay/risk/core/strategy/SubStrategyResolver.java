package com.folypay.risk.core.strategy;

/**
 * 编译期解析固定版本子策略定义；生产实现必须按版本ID或不可变版本标识加载已发布定义。
 */
@FunctionalInterface
public interface SubStrategyResolver {

    /**
     * 解析节点引用的子策略定义。
     *
     * @param node 子策略节点
     * @return 固定引用的子策略定义及稳定引用键，找不到时返回 null
     */
    ResolvedSubStrategy resolve(StrategyNode node);
}
