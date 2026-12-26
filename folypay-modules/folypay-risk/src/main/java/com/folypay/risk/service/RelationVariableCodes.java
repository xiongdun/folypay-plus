package com.folypay.risk.service;

import com.folypay.risk.api.domain.FraudSignalCodes;

import java.util.Set;

/**
 * 关系网络变量编码与取值，供离线变量解析器统一识别。
 */
public final class RelationVariableCodes {

    public static final String FIRST_DEGREE_COUNT = FraudSignalCodes.RELATION_FIRST_DEGREE_COUNT;
    public static final String SECOND_DEGREE_COUNT = FraudSignalCodes.RELATION_SECOND_DEGREE_COUNT;
    public static final String SHARED_NODE_COUNT = FraudSignalCodes.RELATION_SHARED_NODE_COUNT;
    public static final String DENSE_SUBGRAPH_SIZE = FraudSignalCodes.RELATION_DENSE_SUBGRAPH_SIZE;
    public static final String RELATED_OVERDUE_RATE = FraudSignalCodes.RELATION_RELATED_OVERDUE_RATE;
    public static final String RELATED_FRAUD_RATE = FraudSignalCodes.RELATION_RELATED_FRAUD_RATE;

    public static final Set<String> ALL = Set.of(FIRST_DEGREE_COUNT, SECOND_DEGREE_COUNT, SHARED_NODE_COUNT,
        DENSE_SUBGRAPH_SIZE, RELATED_OVERDUE_RATE, RELATED_FRAUD_RATE);

    private RelationVariableCodes() {
    }

    public static boolean isRelationVariable(String code) {
        return code != null && ALL.contains(code);
    }

    public static Object valueOf(String code, RelationNetworkMetrics metrics) {
        return switch (code) {
            case FIRST_DEGREE_COUNT -> java.math.BigDecimal.valueOf(metrics.firstDegreeCount());
            case SECOND_DEGREE_COUNT -> java.math.BigDecimal.valueOf(metrics.secondDegreeCount());
            case SHARED_NODE_COUNT -> java.math.BigDecimal.valueOf(metrics.sharedNodeCount());
            case DENSE_SUBGRAPH_SIZE -> java.math.BigDecimal.valueOf(metrics.denseSubgraphSize());
            case RELATED_OVERDUE_RATE -> metrics.relatedOverdueRate();
            case RELATED_FRAUD_RATE -> metrics.relatedFraudRate();
            default -> throw new IllegalArgumentException("不支持的关系变量编码: " + code);
        };
    }
}
