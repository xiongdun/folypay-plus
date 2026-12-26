package com.folypay.risk.service;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.datasource.FeatureValueOfflineVariableRepository;
import com.folypay.risk.core.variable.RelatedSubjectFeatureResult;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskRelationEdge;
import com.folypay.risk.domain.RiskRelationNode;
import com.folypay.risk.mapper.RiskRelationEdgeMapper;
import com.folypay.risk.mapper.RiskRelationNodeMapper;
import com.folypay.risk.mapper.RiskFeatureValueMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("有界关系网络变量：一度/二度关联、共享节点、稠密子图、关联逾期/欺诈率")
class RelationNetworkQueryServiceTest {

    private final Map<Long, RiskRelationNode> nodes = new LinkedHashMap<>();
    private final Map<Long, RiskRelationEdge> edges = new LinkedHashMap<>();
    private final Map<String, RelatedSubjectFeatureResult> customerFeatures = new LinkedHashMap<>();
    private RiskRelationNodeMapper nodeMapper;
    private RiskRelationEdgeMapper edgeMapper;
    private RelatedSubjectFeatureService relatedSubjectFeatureService;
    private RelationNetworkQueryService service;
    private final LocalDateTime decisionTime = LocalDateTime.of(2026, 12, 20, 10, 0);

    @BeforeEach
    void setUp() {
        nodeMapper = mock(RiskRelationNodeMapper.class);
        edgeMapper = mock(RiskRelationEdgeMapper.class);
        relatedSubjectFeatureService = mock(RelatedSubjectFeatureService.class);
        when(nodeMapper.selectByTypeAndHash(anyString(), anyString())).thenAnswer(invocation -> nodes.values().stream()
            .filter(node -> node.getNodeType().equals(invocation.getArgument(0))
                && node.getNodeHash().equals(invocation.getArgument(1)))
            .findFirst().orElse(null));
        when(nodeMapper.selectById(any())).thenAnswer(invocation -> nodes.get(invocation.getArgument(0)));
        when(edgeMapper.selectConnected(any())).thenAnswer(invocation -> {
            Collection<Long> ids = invocation.getArgument(0);
            List<RiskRelationEdge> matched = new ArrayList<>();
            for (RiskRelationEdge edge : edges.values()) {
                if (ids.contains(edge.getSourceNodeId()) || ids.contains(edge.getTargetNodeId())) {
                    matched.add(edge);
                }
            }
            return matched;
        });
        when(relatedSubjectFeatureService.calculate(anyString(), anyString(), any(LocalDateTime.class)))
            .thenAnswer(invocation -> customerFeatures.getOrDefault(invocation.getArgument(1),
                new RelatedSubjectFeatureResult("CUSTOMER", invocation.getArgument(1), true, "NORMAL", "NONE",
                    1, 1, decisionTime.minusDays(5), decisionTime.minusDays(1), 1, 0, 0, 0)));
        service = new RelationNetworkQueryService(nodeMapper, edgeMapper, relatedSubjectFeatureService);
    }

    @Test
    @DisplayName("团伙共享多个节点输出关联客户、共享节点、稠密子图与关联逾期欺诈率")
    void shouldCalculateGangRelationMetrics() {
        buildGangGraph();

        RelationNetworkMetrics metrics = service.calculate("CUSTOMER", customerHash("A"), decisionTime);

        assertAll(
            () -> assertTrue(metrics.known()),
            () -> assertEquals("NORMAL", metrics.qualityStatus()),
            () -> assertEquals("NONE", metrics.missingReason()),
            () -> assertEquals(2, metrics.firstDegreeCount()),
            () -> assertEquals(1, metrics.secondDegreeCount()),
            () -> assertEquals(4, metrics.sharedNodeCount()),
            () -> assertEquals(4, metrics.denseSubgraphSize()),
            () -> assertEquals(3, metrics.relatedCustomerCount()),
            () -> assertEquals(1, metrics.relatedOverdueCustomerCount()),
            () -> assertEquals(1, metrics.relatedFraudCustomerCount()),
            () -> assertEquals(0, new BigDecimal("0.3333").compareTo(metrics.relatedOverdueRate())),
            () -> assertEquals(0, new BigDecimal("0.3333").compareTo(metrics.relatedFraudRate())),
            () -> assertEquals(8, metrics.exploredNodeCount()),
            () -> assertEquals(9, metrics.exploredEdgeCount()),
            () -> assertFalse(metrics.truncated()),
            () -> assertEquals(8, metrics.participatingNodeIds().size()),
            () -> assertEquals(9, metrics.participatingEdgeIds().size())
        );
    }

    @Test
    @DisplayName("最大跳数为一时只统计一度关联")
    void shouldRespectMaxHopsLimit() {
        buildGangGraph();

        RelationNetworkMetrics metrics = service.calculate("CUSTOMER", customerHash("A"), decisionTime, 1, 100);

        assertAll(
            () -> assertEquals(2, metrics.firstDegreeCount()),
            () -> assertEquals(0, metrics.secondDegreeCount()),
            () -> assertEquals(2, metrics.relatedCustomerCount()),
            () -> assertEquals(2, metrics.sharedNodeCount()),
            () -> assertEquals(3, metrics.denseSubgraphSize()),
            () -> assertEquals(0, new BigDecimal("0.5000").compareTo(metrics.relatedOverdueRate())),
            () -> assertEquals(0, new BigDecimal("0.5000").compareTo(metrics.relatedFraudRate()))
        );
    }

    @Test
    @DisplayName("孤立客户返回真实零值与低团伙规模，不伪装成缺失")
    void shouldReturnZeroRiskMetricsForIsolatedCustomer() {
        addNode(1L, "CUSTOMER", customerHash("A"), decisionTime.minusDays(10));

        RelationNetworkMetrics metrics = service.calculate("CUSTOMER", customerHash("A"), decisionTime);

        assertAll(
            () -> assertTrue(metrics.known()),
            () -> assertEquals("NORMAL", metrics.qualityStatus()),
            () -> assertEquals(0, metrics.firstDegreeCount()),
            () -> assertEquals(0, metrics.secondDegreeCount()),
            () -> assertEquals(0, metrics.sharedNodeCount()),
            () -> assertEquals(1, metrics.denseSubgraphSize()),
            () -> assertEquals(0, metrics.relatedCustomerCount()),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(metrics.relatedOverdueRate())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(metrics.relatedFraudRate())),
            () -> assertEquals(1, metrics.exploredNodeCount()),
            () -> assertEquals(0, metrics.exploredEdgeCount()),
            () -> assertFalse(metrics.truncated())
        );
        verify(relatedSubjectFeatureService, never()).calculate(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("无关系历史客户返回明确缺失语义")
    void shouldReturnMissingForUnknownCustomer() {
        RelationNetworkMetrics metrics = service.calculate("CUSTOMER", customerHash("NEW"), decisionTime);

        assertAll(
            () -> assertFalse(metrics.known()),
            () -> assertEquals("MISSING", metrics.qualityStatus()),
            () -> assertEquals("NO_HISTORY", metrics.missingReason()),
            () -> assertEquals(0, metrics.firstDegreeCount()),
            () -> assertEquals(0, metrics.denseSubgraphSize()),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(metrics.relatedOverdueRate()))
        );
    }

    @Test
    @DisplayName("超过节点上限时截断遍历并保持有界性能")
    void shouldTruncateAtNodeLimitWithinBoundedTime() {
        addNode(1L, "CUSTOMER", customerHash("ROOT"), decisionTime.minusDays(1));
        for (int index = 0; index < 400; index++) {
            long attrId = 10_000L + index;
            long neighborId = 20_000L + index;
            addNode(attrId, "DEVICE", "device-" + index, decisionTime.minusDays(1));
            addNode(neighborId, "CUSTOMER", customerHash("C" + index), decisionTime.minusDays(1));
            addEdge(100_000L + index * 2L, 1L, attrId, "SHARED_DEVICE", decisionTime.minusHours(1));
            addEdge(100_001L + index * 2L, neighborId, attrId, "SHARED_DEVICE", decisionTime.minusHours(1));
        }
        long start = System.nanoTime();

        RelationNetworkMetrics metrics = service.calculate("CUSTOMER", customerHash("ROOT"), decisionTime, 2, 20);

        long elapsedMillis = (System.nanoTime() - start) / 1_000_000L;
        assertAll(
            () -> assertTrue(metrics.truncated()),
            () -> assertTrue(metrics.exploredNodeCount() <= 20),
            () -> assertTrue(metrics.participatingNodeIds().size() <= 20),
            () -> assertTrue(metrics.relatedCustomerCount() <= 19),
            () -> assertTrue(elapsedMillis < 2000, "有界遍历耗时过长: " + elapsedMillis + "ms")
        );
    }

    @Test
    @DisplayName("关系变量可通过离线变量仓库按决策时点读取")
    void shouldExposeRelationVariablesThroughOfflineRepository() {
        buildGangGraph();
        FeatureValueOfflineVariableRepository repository = new FeatureValueOfflineVariableRepository(
            mock(RiskFeatureValueMapper.class), service);
        Instant asOf = decisionTime.toInstant(ZoneOffset.UTC);

        VariableSnapshot firstDegree = repository.findAsOf(RelationVariableCodes.FIRST_DEGREE_COUNT, "V1", "A",
            "OFF-V1", asOf);
        VariableSnapshot overdueRate = repository.findAsOf(RelationVariableCodes.RELATED_OVERDUE_RATE, "V1", "A",
            "OFF-V1", asOf);
        VariableSnapshot unknown = repository.findAsOf(RelationVariableCodes.FIRST_DEGREE_COUNT, "V1", "UNKNOWN",
            "OFF-V1", asOf);

        assertAll(
            () -> assertEquals(0, BigDecimal.valueOf(2).compareTo((BigDecimal) firstDegree.value())),
            () -> assertEquals(asOf, firstDegree.eventTime()),
            () -> assertEquals(asOf, firstDegree.availableTime()),
            () -> assertEquals(0, new BigDecimal("0.3333").compareTo((BigDecimal) overdueRate.value())),
            () -> assertEquals(com.folypay.risk.enums.MissingReason.NOT_COLLECTED, unknown.missingReason())
        );
    }

    private void buildGangGraph() {
        addNode(1L, "CUSTOMER", customerHash("A"), decisionTime.minusDays(20));
        addNode(2L, "CUSTOMER", customerHash("B"), decisionTime.minusDays(18));
        addNode(3L, "CUSTOMER", customerHash("C"), decisionTime.minusDays(15));
        addNode(4L, "CUSTOMER", customerHash("D"), decisionTime.minusDays(10));
        addNode(10L, "DEVICE", "device-x", decisionTime.minusDays(20));
        addNode(11L, "PHONE", "phone-p", decisionTime.minusDays(18));
        addNode(12L, "ADDRESS", "address-z", decisionTime.minusDays(12));
        addNode(13L, "BANK_ACCOUNT", "bank-q", decisionTime.minusDays(9));
        addEdge(101L, 1L, 10L, "SHARED_DEVICE", decisionTime.minusHours(2));
        addEdge(102L, 2L, 10L, "SHARED_DEVICE", decisionTime.minusHours(3));
        addEdge(103L, 3L, 10L, "SHARED_DEVICE", decisionTime.minusHours(4));
        addEdge(104L, 1L, 11L, "SHARED_PHONE", decisionTime.minusHours(5));
        addEdge(105L, 2L, 11L, "SHARED_PHONE", decisionTime.minusHours(6));
        addEdge(106L, 2L, 12L, "SHARED_ADDRESS", decisionTime.minusDays(1));
        addEdge(107L, 4L, 12L, "SHARED_ADDRESS", decisionTime.minusDays(1));
        addEdge(108L, 3L, 13L, "BANK_ACCOUNT", decisionTime.minusDays(2));
        addEdge(109L, 4L, 13L, "BANK_ACCOUNT", decisionTime.minusDays(2));
        customerFeatures.put(customerHash("B"), feature(customerHash("B"), 1, 0));
        customerFeatures.put(customerHash("C"), feature(customerHash("C"), 0, 1));
        customerFeatures.put(customerHash("D"), feature(customerHash("D"), 0, 0));
    }

    private RelatedSubjectFeatureResult feature(String hash, long overdue, long fraud) {
        return new RelatedSubjectFeatureResult("CUSTOMER", hash, true, "NORMAL", "NONE",
            1, 1, decisionTime.minusDays(5), decisionTime.minusDays(1), 1, 0, overdue, fraud);
    }

    private void addNode(Long id, String type, String hash, LocalDateTime seenTime) {
        RiskRelationNode node = new RiskRelationNode();
        node.setNodeId(id);
        node.setNodeType(type);
        node.setNodeHash(hash);
        node.setFirstSeenTime(seenTime);
        node.setLastSeenTime(seenTime);
        node.setRiskFlag("N");
        node.setSourceCount(1);
        node.setDelFlag("0");
        nodes.put(id, node);
    }

    private void addEdge(Long id, Long sourceNodeId, Long targetNodeId, String relationType, LocalDateTime lastSeen) {
        RiskRelationEdge edge = new RiskRelationEdge();
        edge.setEdgeId(id);
        edge.setSourceNodeId(sourceNodeId);
        edge.setTargetNodeId(targetNodeId);
        edge.setRelationType(relationType);
        edge.setWeight(BigDecimal.ONE);
        edge.setFirstSeenTime(lastSeen);
        edge.setLastSeenTime(lastSeen);
        edge.setSourceType("DECISION");
        edge.setDelFlag("0");
        edges.put(id, edge);
    }

    private String customerHash(String customerId) {
        return EncryptUtils.encryptBySha256(customerId);
    }
}
