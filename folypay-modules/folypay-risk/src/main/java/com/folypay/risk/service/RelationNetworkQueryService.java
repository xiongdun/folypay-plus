package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.variable.RelatedSubjectFeatureResult;
import com.folypay.risk.domain.RiskRelationEdge;
import com.folypay.risk.domain.RiskRelationNode;
import com.folypay.risk.mapper.RiskRelationEdgeMapper;
import com.folypay.risk.mapper.RiskRelationNodeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 有界关系网络变量计算：在节点数、跳数与边数上限内遍历客户共享节点关系，
 * 输出一度/二度关联客户数、共享节点数、稠密子图规模及关联逾期/欺诈率。
 */
@RequiredArgsConstructor
@Service
public class RelationNetworkQueryService {

    /** 默认最大关系跳数(客户关系度)。 */
    public static final int DEFAULT_MAX_HOPS = 2;

    /** 默认最大探索节点数。 */
    public static final int DEFAULT_MAX_NODES = 200;

    private static final int ABSOLUTE_MAX_HOPS = 2;

    private static final int ABSOLUTE_MAX_NODES = 1000;

    private static final BigDecimal MIN_EDGE_DECAY_WEIGHT = new BigDecimal("0.05");

    private static final BigDecimal ZERO_RATE = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private final RiskRelationNodeMapper nodeMapper;
    private final RiskRelationEdgeMapper edgeMapper;
    private final RelatedSubjectFeatureService relatedSubjectFeatureService;

    /**
     * 按默认跳数与节点上限计算客户关系网络变量。
     */
    public RelationNetworkMetrics calculate(String subjectType, String subjectHash, LocalDateTime decisionTime) {
        return calculate(subjectType, subjectHash, decisionTime, DEFAULT_MAX_HOPS, DEFAULT_MAX_NODES);
    }

    /**
     * 按显式跳数与节点上限计算客户关系网络变量，超出上限时截断并标记 truncated。
     */
    public RelationNetworkMetrics calculate(String subjectType, String subjectHash, LocalDateTime decisionTime,
                                            int maxHops, int maxNodes) {
        if (StringUtils.isBlank(subjectType) || StringUtils.isBlank(subjectHash)) {
            throw new ServiceException("关系变量缺少主体类型或主体哈希");
        }
        if (decisionTime == null) {
            throw new ServiceException("关系变量缺少决策时点");
        }
        String normalizedType = subjectType.trim().toUpperCase(Locale.ROOT);
        if (!"CUSTOMER".equals(normalizedType)) {
            throw new ServiceException("关系变量仅支持客户主体: " + subjectType);
        }
        int hops = Math.max(1, Math.min(maxHops, ABSOLUTE_MAX_HOPS));
        int nodeLimit = Math.max(1, Math.min(maxNodes, ABSOLUTE_MAX_NODES));
        RiskRelationNode root = nodeMapper.selectByTypeAndHash(normalizedType, subjectHash);
        if (root == null) {
            return RelationNetworkMetrics.missing();
        }

        Map<Long, RiskRelationNode> nodeCache = new LinkedHashMap<>();
        nodeCache.put(root.getNodeId(), root);
        Set<Long> visitedEdges = new LinkedHashSet<>();
        Map<Long, Set<Long>> customerAttributes = new LinkedHashMap<>();
        Map<Long, Set<Long>> attributeCustomers = new LinkedHashMap<>();
        Map<Long, Integer> customerDegree = new LinkedHashMap<>();
        Map<Long, Set<Long>> directAdjacency = new LinkedHashMap<>();
        customerDegree.put(root.getNodeId(), 0);
        List<Long> frontier = new ArrayList<>(List.of(root.getNodeId()));
        int edgeLimit = Math.max(16, nodeLimit * 8);
        boolean truncated = false;

        for (int hop = 1; hop <= hops && !frontier.isEmpty() && !truncated; hop++) {
            List<Long> nextFrontier = new ArrayList<>();
            for (Long customerId : frontier) {
                if (truncated) {
                    break;
                }
                for (RiskRelationEdge edge : connectedEdges(customerId)) {
                    if (!isValidAt(edge, decisionTime) || !recordEdge(visitedEdges, edge, edgeLimit)) {
                        if (visitedEdges.size() >= edgeLimit) {
                            truncated = true;
                            break;
                        }
                        continue;
                    }
                    Long neighborId = otherNodeId(edge, customerId);
                    RiskRelationNode neighborNode = loadNode(nodeCache, neighborId, nodeLimit);
                    if (neighborNode == null) {
                        truncated = true;
                        break;
                    }
                    if ("CUSTOMER".equalsIgnoreCase(neighborNode.getNodeType())) {
                        addDirectCustomer(customerId, neighborId, hop, customerDegree, directAdjacency,
                            nextFrontier);
                        continue;
                    }
                    customerAttributes.computeIfAbsent(customerId, ignored -> new LinkedHashSet<>())
                        .add(neighborId);
                    attributeCustomers.computeIfAbsent(neighborId, ignored -> new LinkedHashSet<>())
                        .add(customerId);
                    for (RiskRelationEdge attrEdge : connectedEdges(neighborId)) {
                        if (!isValidAt(attrEdge, decisionTime) || !recordEdge(visitedEdges, attrEdge, edgeLimit)) {
                            if (visitedEdges.size() >= edgeLimit) {
                                truncated = true;
                                break;
                            }
                            continue;
                        }
                        Long neighborCustomerId = otherNodeId(attrEdge, neighborId);
                        if (neighborCustomerId.equals(customerId)) {
                            continue;
                        }
                        RiskRelationNode customerNode = loadNode(nodeCache, neighborCustomerId, nodeLimit);
                        if (customerNode == null) {
                            truncated = true;
                            break;
                        }
                        if (!"CUSTOMER".equalsIgnoreCase(customerNode.getNodeType())) {
                            continue;
                        }
                        attributeCustomers.get(neighborId).add(neighborCustomerId);
                        customerAttributes.computeIfAbsent(neighborCustomerId, ignored -> new LinkedHashSet<>())
                            .add(neighborId);
                        if (!customerDegree.containsKey(neighborCustomerId)) {
                            customerDegree.put(neighborCustomerId, hop);
                            nextFrontier.add(neighborCustomerId);
                        }
                    }
                    if (truncated) {
                        break;
                    }
                }
            }
            frontier = nextFrontier;
        }

        long firstDegree = customerDegree.entrySet().stream().filter(entry -> entry.getValue() == 1).count();
        long secondDegree = customerDegree.entrySet().stream().filter(entry -> entry.getValue() == 2).count();
        long sharedNodes = attributeCustomers.values().stream().filter(customers -> customers.size() >= 2).count();
        long denseSubgraphSize = denseSubgraphSize(customerDegree.keySet(), attributeCustomers, directAdjacency);
        List<Long> relatedCustomerIds = customerDegree.keySet().stream()
            .filter(id -> !id.equals(root.getNodeId())).toList();
        long overdueCustomers = 0;
        long fraudCustomers = 0;
        for (Long relatedId : relatedCustomerIds) {
            RiskRelationNode customer = nodeCache.get(relatedId);
            if (customer == null || StringUtils.isBlank(customer.getNodeHash())) {
                continue;
            }
            RelatedSubjectFeatureResult feature = relatedSubjectFeatureService.calculate("CUSTOMER",
                customer.getNodeHash(), decisionTime);
            if (feature != null) {
                if (feature.overdueCount() > 0) {
                    overdueCustomers++;
                }
                if (feature.fraudCount() > 0) {
                    fraudCustomers++;
                }
            }
        }
        BigDecimal overdueRate = rate(overdueCustomers, relatedCustomerIds.size());
        BigDecimal fraudRate = rate(fraudCustomers, relatedCustomerIds.size());
        return new RelationNetworkMetrics(true, "NORMAL", "NONE", firstDegree, secondDegree, sharedNodes,
            denseSubgraphSize, relatedCustomerIds.size(), overdueCustomers, fraudCustomers, overdueRate, fraudRate,
            nodeCache.size(), visitedEdges.size(), truncated, List.copyOf(nodeCache.keySet()),
            List.copyOf(visitedEdges));
    }

    private List<RiskRelationEdge> connectedEdges(Long nodeId) {
        List<RiskRelationEdge> edges = edgeMapper.selectConnected(List.of(nodeId));
        return edges == null ? List.of() : edges;
    }

    private boolean isValidAt(RiskRelationEdge edge, LocalDateTime decisionTime) {
        if (edge == null || edge.getLastSeenTime() == null || edge.getLastSeenTime().isAfter(decisionTime)) {
            return false;
        }
        BigDecimal weight = RelationNetworkService.decayedWeight(edge, decisionTime);
        return weight.compareTo(MIN_EDGE_DECAY_WEIGHT) >= 0;
    }

    private boolean recordEdge(Set<Long> visitedEdges, RiskRelationEdge edge, int edgeLimit) {
        if (edge.getEdgeId() == null) {
            return true;
        }
        if (visitedEdges.contains(edge.getEdgeId())) {
            return true;
        }
        if (visitedEdges.size() >= edgeLimit) {
            return false;
        }
        visitedEdges.add(edge.getEdgeId());
        return true;
    }

    private Long otherNodeId(RiskRelationEdge edge, Long nodeId) {
        if (nodeId.equals(edge.getSourceNodeId())) {
            return edge.getTargetNodeId();
        }
        if (nodeId.equals(edge.getTargetNodeId())) {
            return edge.getSourceNodeId();
        }
        return null;
    }

    private RiskRelationNode loadNode(Map<Long, RiskRelationNode> nodeCache, Long nodeId, int nodeLimit) {
        if (nodeId == null) {
            return null;
        }
        RiskRelationNode cached = nodeCache.get(nodeId);
        if (cached != null) {
            return cached;
        }
        if (nodeCache.size() >= nodeLimit) {
            return null;
        }
        RiskRelationNode loaded = nodeMapper.selectById(nodeId);
        if (loaded == null) {
            return null;
        }
        nodeCache.put(nodeId, loaded);
        return loaded;
    }

    private void addDirectCustomer(Long customerId, Long neighborId, int hop, Map<Long, Integer> customerDegree,
                                   Map<Long, Set<Long>> directAdjacency, List<Long> nextFrontier) {
        directAdjacency.computeIfAbsent(customerId, ignored -> new LinkedHashSet<>()).add(neighborId);
        directAdjacency.computeIfAbsent(neighborId, ignored -> new LinkedHashSet<>()).add(customerId);
        if (!customerDegree.containsKey(neighborId)) {
            customerDegree.put(neighborId, hop);
            nextFrontier.add(neighborId);
        }
    }

    private long denseSubgraphSize(Set<Long> customerIds, Map<Long, Set<Long>> attributeCustomers,
                                   Map<Long, Set<Long>> directAdjacency) {
        if (customerIds.isEmpty()) {
            return 0;
        }
        Map<Long, Long> parent = new HashMap<>();
        for (Long customerId : customerIds) {
            parent.put(customerId, customerId);
        }
        for (Set<Long> customers : attributeCustomers.values()) {
            List<Long> members = customers.stream().filter(customerIds::contains).toList();
            for (int index = 1; index < members.size(); index++) {
                union(parent, members.get(0), members.get(index));
            }
        }
        for (Map.Entry<Long, Set<Long>> entry : directAdjacency.entrySet()) {
            if (!customerIds.contains(entry.getKey())) {
                continue;
            }
            for (Long neighbor : entry.getValue()) {
                if (customerIds.contains(neighbor)) {
                    union(parent, entry.getKey(), neighbor);
                }
            }
        }
        Map<Long, Long> componentSizes = new HashMap<>();
        for (Long customerId : customerIds) {
            Long root = find(parent, customerId);
            componentSizes.merge(root, 1L, Long::sum);
        }
        return componentSizes.values().stream().mapToLong(Long::longValue).max().orElse(0);
    }

    private Long find(Map<Long, Long> parent, Long id) {
        Long current = id;
        while (!parent.get(current).equals(current)) {
            parent.put(current, parent.get(parent.get(current)));
            current = parent.get(current);
        }
        return current;
    }

    private void union(Map<Long, Long> parent, Long left, Long right) {
        Long leftRoot = find(parent, left);
        Long rightRoot = find(parent, right);
        if (!leftRoot.equals(rightRoot)) {
            parent.put(rightRoot, leftRoot);
        }
    }

    private BigDecimal rate(long count, int total) {
        if (total <= 0) {
            return ZERO_RATE;
        }
        return BigDecimal.valueOf(count).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
    }
}
