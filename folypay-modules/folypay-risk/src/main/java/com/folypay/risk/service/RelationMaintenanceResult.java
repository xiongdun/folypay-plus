package com.folypay.risk.service;

import java.util.List;

/**
 * 关系网络增量维护结果，记录节点与边的创建/更新数量及参与标识。
 */
public record RelationMaintenanceResult(
    Long customerNodeId,
    int nodesCreated,
    int nodesUpdated,
    int edgesCreated,
    int edgesUpdated,
    List<Long> nodeIds,
    List<Long> edgeIds
) {
}
