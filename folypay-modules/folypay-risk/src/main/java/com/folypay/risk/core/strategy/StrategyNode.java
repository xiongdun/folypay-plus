package com.folypay.risk.core.strategy;

import java.util.Map;

/**
 * 策略 DAG 节点定义。
 *
 * @param nodeId        节点唯一标识
 * @param nodeType      节点类型，编译时按白名单校验
 * @param configuration 节点业务配置，创建时深不可变化
 */
public record StrategyNode(String nodeId, String nodeType, Map<String, Object> configuration) {

    public StrategyNode {
        configuration = StrategyValues.immutableMap(configuration);
    }

    /**
     * 创建无业务配置的节点。
     *
     * @param nodeId   节点唯一标识
     * @param nodeType 节点类型
     * @return 节点定义
     */
    public static StrategyNode of(String nodeId, String nodeType) {
        return new StrategyNode(nodeId, nodeType, Map.of());
    }
}
