package com.folypay.risk.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 客户有界关系网络变量计算结果。
 */
public record RelationNetworkMetrics(
    boolean known,
    String qualityStatus,
    String missingReason,
    long firstDegreeCount,
    long secondDegreeCount,
    long sharedNodeCount,
    long denseSubgraphSize,
    long relatedCustomerCount,
    long relatedOverdueCustomerCount,
    long relatedFraudCustomerCount,
    BigDecimal relatedOverdueRate,
    BigDecimal relatedFraudRate,
    int exploredNodeCount,
    int exploredEdgeCount,
    boolean truncated,
    List<Long> participatingNodeIds,
    List<Long> participatingEdgeIds
) {

    private static final BigDecimal ZERO_RATE = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    /** 无任何关系历史的客户返回明确缺失语义。 */
    public static RelationNetworkMetrics missing() {
        return new RelationNetworkMetrics(false, "MISSING", "NO_HISTORY",
            0, 0, 0, 0, 0, 0, 0, ZERO_RATE, ZERO_RATE, 0, 0, false, List.of(), List.of());
    }
}
