package com.folypay.risk.core.strategy;

import java.util.Map;

/**
 * 策略 DAG 节点定义。
 *
 * @param nodeId        节点唯一标识
 * @param nodeType      节点类型，编译时按白名单校验
 * @param configuration 节点业务配置，创建时深不可变化
 * @param stage         节点所属阶段编码，可为空表示未声明阶段
 */
public record StrategyNode(String nodeId, String nodeType, Map<String, Object> configuration, String stage) {

    public StrategyNode {
        configuration = StrategyValues.immutableMap(configuration);
        stage = normalizeStage(stage);
    }

    /**
     * 创建未声明阶段归属的节点。
     *
     * @param nodeId        节点唯一标识
     * @param nodeType      节点类型
     * @param configuration 节点业务配置
     */
    public StrategyNode(String nodeId, String nodeType, Map<String, Object> configuration) {
        this(nodeId, nodeType, configuration, null);
    }

    /**
     * 创建无业务配置的节点。
     *
     * @param nodeId   节点唯一标识
     * @param nodeType 节点类型
     * @return 节点定义
     */
    public static StrategyNode of(String nodeId, String nodeType) {
        return new StrategyNode(nodeId, nodeType, Map.of(), null);
    }

    /**
     * 创建归属指定阶段的节点。
     *
     * @param nodeId        节点唯一标识
     * @param nodeType      节点类型
     * @param configuration 节点业务配置
     * @param stage         阶段编码
     * @return 节点定义
     */
    public static StrategyNode staged(String nodeId, String nodeType, Map<String, Object> configuration,
                                      String stage) {
        return new StrategyNode(nodeId, nodeType, configuration, stage);
    }

    private static String normalizeStage(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed.toUpperCase(java.util.Locale.ROOT);
    }
}
