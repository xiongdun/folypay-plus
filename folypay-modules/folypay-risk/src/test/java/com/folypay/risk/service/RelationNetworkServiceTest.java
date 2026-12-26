package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskRelationEdge;
import com.folypay.risk.domain.RiskRelationNode;
import com.folypay.risk.mapper.RiskRelationEdgeMapper;
import com.folypay.risk.mapper.RiskRelationNodeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("关系节点与边增量维护、幂等、更新、时间衰减与来源追溯")
class RelationNetworkServiceTest {

    private final Map<String, RiskRelationNode> nodes = new LinkedHashMap<>();
    private final Map<String, RiskRelationEdge> edges = new LinkedHashMap<>();
    private RiskRelationNodeMapper nodeMapper;
    private RiskRelationEdgeMapper edgeMapper;
    private RelationNetworkService service;

    @BeforeEach
    void setUp() {
        nodeMapper = mock(RiskRelationNodeMapper.class);
        edgeMapper = mock(RiskRelationEdgeMapper.class);
        when(nodeMapper.selectByTypeAndHash(any(), any())).thenAnswer(invocation ->
            nodes.get(invocation.getArgument(0) + "|" + invocation.getArgument(1)));
        when(nodeMapper.insert(any(RiskRelationNode.class))).thenAnswer(invocation -> {
            RiskRelationNode node = invocation.getArgument(0);
            assertNotNull(node.getNodeId());
            nodes.put(node.getNodeType() + "|" + node.getNodeHash(), node);
            return 1;
        });
        when(nodeMapper.updateById(any(RiskRelationNode.class))).thenAnswer(invocation -> {
            RiskRelationNode node = invocation.getArgument(0);
            nodes.put(node.getNodeType() + "|" + node.getNodeHash(), node);
            return 1;
        });
        when(edgeMapper.selectBySourceTargetRelation(any(), any(), any())).thenAnswer(invocation ->
            edges.get(invocation.getArgument(0) + "|" + invocation.getArgument(1) + "|" + invocation.getArgument(2)));
        when(edgeMapper.insert(any(RiskRelationEdge.class))).thenAnswer(invocation -> {
            RiskRelationEdge edge = invocation.getArgument(0);
            assertNotNull(edge.getEdgeId());
            edges.put(edge.getSourceNodeId() + "|" + edge.getTargetNodeId() + "|" + edge.getRelationType(), edge);
            return 1;
        });
        when(edgeMapper.updateById(any(RiskRelationEdge.class))).thenAnswer(invocation -> {
            RiskRelationEdge edge = invocation.getArgument(0);
            edges.put(edge.getSourceNodeId() + "|" + edge.getTargetNodeId() + "|" + edge.getRelationType(), edge);
            return 1;
        });
        service = new RelationNetworkService(nodeMapper, edgeMapper);
    }

    @Test
    @DisplayName("从决策增量维护节点边，重复来源幂等且不重复累计")
    void shouldMaintainFromDecisionIdempotently() {
        LocalDateTime t1 = LocalDateTime.of(2026, 10, 1, 10, 0);
        RiskDecision decision = decision(100L, 1L, 200L, t1, "PASS");
        Map<String, String> subjects = Map.of("DEVICE", "dev-hash", "PHONE", "phone-hash");

        RelationMaintenanceResult first = service.maintainFromDecision(decision, subjects);
        RelationMaintenanceResult replay = service.maintainFromDecision(decision, subjects);

        String customerHash = EncryptUtils.encryptBySha256("100");
        assertAll(
            () -> assertEquals(3, first.nodesCreated()),
            () -> assertEquals(2, first.edgesCreated()),
            () -> assertEquals(0, replay.nodesCreated()),
            () -> assertEquals(0, replay.edgesCreated()),
            () -> assertEquals(0, replay.edgesUpdated()),
            () -> assertEquals(3, nodes.size()),
            () -> assertEquals(2, edges.size()),
            () -> assertNotNull(nodes.get("CUSTOMER|" + customerHash)),
            () -> assertNotNull(nodes.get("DEVICE|dev-hash")),
            () -> assertNotNull(nodes.get("PHONE|phone-hash")),
            () -> assertEquals(t1, nodes.get("CUSTOMER|" + customerHash).getFirstSeenTime()),
            () -> assertEquals(t1, nodes.get("CUSTOMER|" + customerHash).getLastSeenTime()),
            () -> assertEquals(2, nodes.get("CUSTOMER|" + customerHash).getSourceCount()),
            () -> assertEquals(1, nodes.get("DEVICE|dev-hash").getSourceCount()),
            () -> assertEquals(1, nodes.get("PHONE|phone-hash").getSourceCount()),
            () -> assertEquals(3, first.nodeIds().size()),
            () -> assertEquals(2, first.edgeIds().size())
        );
        RiskRelationEdge deviceEdge = edges.get(first.customerNodeId() + "|"
            + nodes.get("DEVICE|dev-hash").getNodeId() + "|SHARED_DEVICE");
        assertAll(
            () -> assertNotNull(deviceEdge),
            () -> assertEquals("DECISION", deviceEdge.getSourceType()),
            () -> assertEquals(1L, deviceEdge.getSourceDecisionId()),
            () -> assertEquals(200L, deviceEdge.getSourceApplyId()),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(deviceEdge.getWeight())),
            () -> assertEquals("DECISION:1:APPLY:200:DECISION:1", deviceEdge.getEvidenceRef()),
            () -> assertEquals(t1, deviceEdge.getFirstSeenTime()),
            () -> assertEquals(t1, deviceEdge.getLastSeenTime())
        );
    }

    @Test
    @DisplayName("新增来源追加历史引用并更新时间与权重，决策拒绝标记风险节点")
    void shouldAppendHistoricalSourcesAndUpdateRelation() {
        LocalDateTime t1 = LocalDateTime.of(2026, 10, 1, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 11, 1, 10, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 11, 15, 10, 0);
        RiskDecision decision = decision(100L, 1L, 200L, t1, "PASS");
        RelationMaintenanceResult first = service.maintainFromDecision(decision, Map.of("DEVICE", "dev-hash"));
        Long customerNodeId = first.customerNodeId();
        Long deviceNodeId = nodes.get("DEVICE|dev-hash").getNodeId();

        service.maintainFromCredit(100L, 300L, "CR-9", t2, Map.of("DEVICE", "dev-hash"));
        service.maintainFromBehavior(100L, 300L, "BEH-7", t3, Map.of("DEVICE", "dev-hash"));

        RiskRelationEdge edge = edges.get(customerNodeId + "|" + deviceNodeId + "|SHARED_DEVICE");
        RiskRelationNode customerNode = nodes.get("CUSTOMER|" + EncryptUtils.encryptBySha256("100"));
        RiskRelationNode deviceNode = nodes.get("DEVICE|dev-hash");
        assertAll(
            () -> assertEquals(1, edges.size()),
            () -> assertEquals(t1, edge.getFirstSeenTime()),
            () -> assertEquals(t3, edge.getLastSeenTime()),
            () -> assertEquals("BEHAVIOR", edge.getSourceType()),
            () -> assertEquals(300L, edge.getSourceApplyId()),
            () -> assertEquals(0, BigDecimal.valueOf(3).compareTo(edge.getWeight())),
            () -> assertTrue(edge.getEvidenceRef().contains("DECISION:1:APPLY:200:DECISION:1")),
            () -> assertTrue(edge.getEvidenceRef().contains("CREDIT:CR-9:APPLY:300")),
            () -> assertTrue(edge.getEvidenceRef().contains("BEHAVIOR:BEH-7:APPLY:300")),
            () -> assertEquals(3, edge.getEvidenceRef().split(";").length),
            () -> assertEquals(3, customerNode.getSourceCount()),
            () -> assertEquals(3, deviceNode.getSourceCount()),
            () -> assertEquals(t1, customerNode.getFirstSeenTime()),
            () -> assertEquals(t3, customerNode.getLastSeenTime())
        );

        RiskDecision rejected = decision(100L, 2L, 201L, t3, "REJECT");
        rejected.setRiskLevel("HIGH");
        service.maintainFromDecision(rejected, Map.of("DEVICE", "dev-hash"));
        assertAll(
            () -> assertEquals("Y", nodes.get("CUSTOMER|" + EncryptUtils.encryptBySha256("100")).getRiskFlag()),
            () -> assertEquals("HIGH", nodes.get("DEVICE|dev-hash").getRiskLevel())
        );
    }

    @Test
    @DisplayName("关系边按最近出现时间计算时间衰减权重")
    void shouldDecayEdgeWeightByLastSeenTime() {
        LocalDateTime base = LocalDateTime.of(2026, 1, 1, 0, 0);
        RiskRelationEdge edge = new RiskRelationEdge();
        edge.setWeight(BigDecimal.valueOf(2));
        edge.setLastSeenTime(base);

        assertAll(
            () -> assertEquals(0, new BigDecimal("2.000000").compareTo(service.decayedWeight(edge, base))),
            () -> assertEquals(0, new BigDecimal("1.000000").compareTo(
                service.decayedWeight(edge, base.plusDays(90)))),
            () -> assertEquals(0, new BigDecimal("0.500000").compareTo(
                service.decayedWeight(edge, base.plusDays(180)))),
            () -> assertEquals(0, new BigDecimal("0.500000").compareTo(
                service.decayedWeight(edge, base.plusDays(60), 30))),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(
                service.decayedWeight(edge, base.minusSeconds(1)))),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(
                service.decayedWeight(null, base)))
        );
    }

    @Test
    @DisplayName("不支持的关系主体类型与缺失参数被拒绝")
    void shouldRejectInvalidMaintenanceInput() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 1, 10, 0);
        assertThrows(ServiceException.class, () -> service.maintainFromCredit(100L, 200L, "C1", time,
            Map.of("CAMERA", "cam-hash")));
        assertThrows(ServiceException.class, () -> service.maintainFromCredit(null, 200L, "C1", time,
            Map.of("DEVICE", "dev-hash")));
        assertThrows(ServiceException.class, () -> service.maintainFromCredit(100L, 200L, "", time,
            Map.of("DEVICE", "dev-hash")));
        assertThrows(ServiceException.class, () -> service.maintainFromCredit(100L, 200L, "C1", null,
            Map.of("DEVICE", "dev-hash")));
        assertTrue(service.maintainFromCredit(100L, 200L, "C1", time, Map.of()).nodeIds().isEmpty());
    }

    private RiskDecision decision(Long customerId, Long decisionId, Long bizId, LocalDateTime eventTime,
                                  String result) {
        RiskDecision decision = new RiskDecision();
        decision.setCustomerId(customerId);
        decision.setDecisionId(decisionId);
        decision.setBizId(bizId);
        decision.setDecisionTime(eventTime);
        decision.setRiskResult(result);
        return decision;
    }
}
