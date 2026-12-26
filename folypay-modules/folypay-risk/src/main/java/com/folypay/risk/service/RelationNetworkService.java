package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskRelationEdge;
import com.folypay.risk.domain.RiskRelationNode;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskRelationEdgeMapper;
import com.folypay.risk.mapper.RiskRelationNodeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 关系网络增量维护服务：从决策、行为与信用数据幂等写入关系节点与边，
 * 保留来源引用历史并支持按最近出现时间计算时间衰减权重。
 */
@RequiredArgsConstructor
@Service
public class RelationNetworkService {

    /** 默认时间衰减半衰期(天)。 */
    public static final int DEFAULT_HALF_LIFE_DAYS = 90;

    private static final Set<String> SUPPORTED_SUBJECT_TYPES = Set.of(
        "DEVICE", "PHONE", "IDENTITY", "ADDRESS", "BANK_ACCOUNT", "CONTACT", "STORE");

    private static final Map<String, String> RELATION_TYPES = Map.of(
        "DEVICE", "SHARED_DEVICE",
        "PHONE", "SHARED_PHONE",
        "ADDRESS", "SHARED_ADDRESS",
        "BANK_ACCOUNT", "BANK_ACCOUNT",
        "CONTACT", "CONTACT",
        "STORE", "STORE_VISIT",
        "IDENTITY", "IDENTITY");

    private static final int MAX_EVIDENCE_LENGTH = 500;

    private static final BigDecimal MAX_WEIGHT = BigDecimal.valueOf(5);

    private final RiskRelationNodeMapper nodeMapper;
    private final RiskRelationEdgeMapper edgeMapper;

    /**
     * 从风险决策增量维护关系网络。
     */
    @Transactional(rollbackFor = Exception.class)
    public RelationMaintenanceResult maintainFromDecision(RiskDecision decision,
                                                          Map<String, String> subjectHashes) {
        if (decision == null || decision.getCustomerId() == null) {
            throw new ServiceException("关系维护缺少决策或客户ID");
        }
        LocalDateTime eventTime = decision.getDecisionTime() != null
            ? decision.getDecisionTime() : LocalDateTime.now();
        String riskFlag = RiskResult.REJECT.getCode().equalsIgnoreCase(decision.getRiskResult())
            || StringUtils.blankToDefault(decision.getRiskLevel(), "").toUpperCase(Locale.ROOT).contains("HIGH")
            ? "Y" : null;
        String riskLevel = riskFlag == null ? null : StringUtils.blankToDefault(decision.getRiskLevel(), "HIGH");
        return maintain(decision.getCustomerId(), decision.getBizId(), decision.getDecisionId(),
            "DECISION", String.valueOf(decision.getDecisionId()), eventTime, subjectHashes, riskFlag, riskLevel);
    }

    /**
     * 从行为数据增量维护关系网络。
     */
    @Transactional(rollbackFor = Exception.class)
    public RelationMaintenanceResult maintainFromBehavior(Long customerId, Long applyId, String sourceId,
                                                          LocalDateTime eventTime,
                                                          Map<String, String> subjectHashes) {
        return maintain(customerId, applyId, null, "BEHAVIOR", sourceId, eventTime, subjectHashes, null, null);
    }

    /**
     * 从信用业务数据增量维护关系网络。
     */
    @Transactional(rollbackFor = Exception.class)
    public RelationMaintenanceResult maintainFromCredit(Long customerId, Long applyId, String sourceId,
                                                        LocalDateTime eventTime,
                                                        Map<String, String> subjectHashes) {
        return maintain(customerId, applyId, null, "CREDIT", sourceId, eventTime, subjectHashes, null, null);
    }

    /**
     * 通用增量维护入口：同一来源重复写入幂等，不重复累计引用数。
     */
    @Transactional(rollbackFor = Exception.class)
    public RelationMaintenanceResult maintain(Long customerId, Long applyId, Long decisionId, String sourceType,
                                              String sourceId, LocalDateTime eventTime,
                                              Map<String, String> subjectHashes, String riskFlag,
                                              String riskLevel) {
        if (customerId == null) {
            throw new ServiceException("关系维护缺少客户ID");
        }
        if (StringUtils.isBlank(sourceType) || StringUtils.isBlank(sourceId)) {
            throw new ServiceException("关系维护缺少来源类型或来源编号");
        }
        if (eventTime == null) {
            throw new ServiceException("关系维护缺少事件时间");
        }
        if (subjectHashes == null || subjectHashes.isEmpty()) {
            return new RelationMaintenanceResult(null, 0, 0, 0, 0, List.of(), List.of());
        }
        String normalizedSourceType = sourceType.trim().toUpperCase(Locale.ROOT);
        String customerHash = EncryptUtils.encryptBySha256(String.valueOf(customerId));
        List<Long> nodeIds = new ArrayList<>();
        List<Long> edgeIds = new ArrayList<>();
        int[] nodes = new int[2];
        int[] edges = new int[2];
        NodeOutcome customerNode = upsertNode("CUSTOMER", customerHash, eventTime, riskFlag, riskLevel, nodes);
        nodeIds.add(customerNode.node().getNodeId());
        for (Map.Entry<String, String> entry : subjectHashes.entrySet()) {
            String subjectType = StringUtils.blankToDefault(entry.getKey(), "").trim().toUpperCase(Locale.ROOT);
            if (!SUPPORTED_SUBJECT_TYPES.contains(subjectType)) {
                throw new ServiceException("不支持的关系主体类型: " + entry.getKey());
            }
            if (StringUtils.isBlank(entry.getValue())) {
                continue;
            }
            String relationType = relationTypeFor(subjectType);
            NodeOutcome attributeNode = upsertNode(subjectType, entry.getValue(), eventTime, riskFlag, riskLevel,
                nodes);
            EdgeOutcome edge = upsertEdge(customerNode.node(), attributeNode.node(), relationType, eventTime,
                applyId, decisionId, normalizedSourceType, sourceId, edges);
            if (edge.createdOrNewSource()) {
                incrementSourceCount(customerNode.node(), nodes);
                incrementSourceCount(attributeNode.node(), nodes);
                if (customerNode.node().getNodeId().equals(attributeNode.node().getNodeId())) {
                    // 防御性处理，正常主体类型不同不会相同
                    incrementSourceCount(customerNode.node(), nodes);
                }
            }
            nodeIds.add(attributeNode.node().getNodeId());
            edgeIds.add(edge.edge().getEdgeId());
        }
        return new RelationMaintenanceResult(customerNode.node().getNodeId(), nodes[0], nodes[1], edges[0], edges[1],
            nodeIds, edgeIds);
    }

    /**
     * 按关系边最近出现时间计算时间衰减后的权重，决策时点之前尚未出现的边权重为 0。
     */
    public static BigDecimal decayedWeight(RiskRelationEdge edge, LocalDateTime asOf, int halfLifeDays) {
        if (edge == null || asOf == null || edge.getLastSeenTime() == null) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        if (edge.getLastSeenTime().isAfter(asOf)) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        int halfLife = halfLifeDays > 0 ? halfLifeDays : DEFAULT_HALF_LIFE_DAYS;
        double ageDays = Math.max(0D, Duration.between(edge.getLastSeenTime(), asOf).toSeconds() / 86400D);
        double weight = edge.getWeight() == null ? 1D : edge.getWeight().doubleValue();
        double decayed = weight * Math.pow(0.5D, ageDays / halfLife);
        return BigDecimal.valueOf(decayed).setScale(6, RoundingMode.HALF_UP);
    }

    public static BigDecimal decayedWeight(RiskRelationEdge edge, LocalDateTime asOf) {
        return decayedWeight(edge, asOf, DEFAULT_HALF_LIFE_DAYS);
    }

    /**
     * 主体类型对应的关系类型编码。
     */
    public static String relationTypeFor(String subjectType) {
        String normalized = StringUtils.blankToDefault(subjectType, "").trim().toUpperCase(Locale.ROOT);
        String relationType = RELATION_TYPES.get(normalized);
        if (relationType == null) {
            throw new ServiceException("不支持的关系主体类型: " + subjectType);
        }
        return relationType;
    }

    private NodeOutcome upsertNode(String nodeType, String nodeHash, LocalDateTime eventTime, String riskFlag,
                                   String riskLevel, int[] counters) {
        RiskRelationNode existing = nodeMapper.selectByTypeAndHash(nodeType, nodeHash);
        if (existing == null) {
            RiskRelationNode node = new RiskRelationNode();
            node.setNodeId(IdWorker.getId());
            node.setNodeType(nodeType);
            node.setNodeHash(nodeHash);
            node.setFirstSeenTime(eventTime);
            node.setLastSeenTime(eventTime);
            node.setRiskFlag("Y".equals(riskFlag) ? "Y" : "N");
            node.setRiskLevel(StringUtils.blankToDefault(riskLevel, ""));
            node.setSourceCount(0);
            node.setDelFlag("0");
            if (nodeMapper.insert(node) <= 0) {
                throw new ServiceException("关系节点保存失败");
            }
            counters[0]++;
            return new NodeOutcome(node, true);
        }
        boolean changed = false;
        if (existing.getFirstSeenTime() == null || eventTime.isBefore(existing.getFirstSeenTime())) {
            existing.setFirstSeenTime(eventTime);
            changed = true;
        }
        if (existing.getLastSeenTime() == null || eventTime.isAfter(existing.getLastSeenTime())) {
            existing.setLastSeenTime(eventTime);
            changed = true;
        }
        if ("Y".equals(riskFlag) && !"Y".equals(existing.getRiskFlag())) {
            existing.setRiskFlag("Y");
            if (StringUtils.isNotBlank(riskLevel)) {
                existing.setRiskLevel(riskLevel);
            }
            changed = true;
        } else if (StringUtils.isNotBlank(riskLevel) && StringUtils.isBlank(existing.getRiskLevel())) {
            existing.setRiskLevel(riskLevel);
            changed = true;
        }
        if (changed) {
            if (nodeMapper.updateById(existing) <= 0) {
                throw new ServiceException("关系节点更新失败");
            }
            counters[1]++;
        }
        return new NodeOutcome(existing, false);
    }

    private EdgeOutcome upsertEdge(RiskRelationNode source, RiskRelationNode target, String relationType,
                                   LocalDateTime eventTime, Long applyId, Long decisionId, String sourceType,
                                   String sourceId, int[] counters) {
        String token = sourceRefToken(sourceType, sourceId, applyId, decisionId);
        RiskRelationEdge existing = edgeMapper.selectBySourceTargetRelation(source.getNodeId(),
            target.getNodeId(), relationType);
        if (existing == null) {
            RiskRelationEdge edge = new RiskRelationEdge();
            edge.setEdgeId(IdWorker.getId());
            edge.setSourceNodeId(source.getNodeId());
            edge.setTargetNodeId(target.getNodeId());
            edge.setRelationType(relationType);
            edge.setWeight(BigDecimal.ONE);
            edge.setFirstSeenTime(eventTime);
            edge.setLastSeenTime(eventTime);
            edge.setSourceApplyId(applyId);
            edge.setSourceDecisionId(decisionId);
            edge.setSourceType(sourceType);
            edge.setEvidenceRef(token);
            edge.setDelFlag("0");
            if (edgeMapper.insert(edge) <= 0) {
                throw new ServiceException("关系边保存失败");
            }
            counters[0]++;
            return new EdgeOutcome(edge, true);
        }
        boolean changed = false;
        boolean newSource = false;
        List<String> refs = splitEvidence(existing.getEvidenceRef());
        if (!refs.contains(token)) {
            refs.add(token);
            existing.setEvidenceRef(joinEvidence(refs));
            existing.setWeight(BigDecimal.valueOf(Math.min(MAX_WEIGHT.intValue(), refs.size())));
            newSource = true;
            changed = true;
        }
        if (existing.getFirstSeenTime() == null || eventTime.isBefore(existing.getFirstSeenTime())) {
            existing.setFirstSeenTime(eventTime);
            changed = true;
        }
        if (existing.getLastSeenTime() == null || eventTime.isAfter(existing.getLastSeenTime())) {
            existing.setLastSeenTime(eventTime);
            changed = true;
        }
        if (applyId != null && !applyId.equals(existing.getSourceApplyId())) {
            existing.setSourceApplyId(applyId);
            changed = true;
        }
        if (decisionId != null && !decisionId.equals(existing.getSourceDecisionId())) {
            existing.setSourceDecisionId(decisionId);
            changed = true;
        }
        if (!sourceType.equals(existing.getSourceType())) {
            existing.setSourceType(sourceType);
            changed = true;
        }
        if (changed) {
            if (edgeMapper.updateById(existing) <= 0) {
                throw new ServiceException("关系边更新失败");
            }
            counters[1]++;
        }
        return new EdgeOutcome(existing, newSource);
    }

    private void incrementSourceCount(RiskRelationNode node, int[] counters) {
        int current = node.getSourceCount() == null ? 0 : node.getSourceCount();
        node.setSourceCount(current + 1);
        if (nodeMapper.updateById(node) <= 0) {
            throw new ServiceException("关系节点引用计数更新失败");
        }
        counters[1]++;
    }

    private String sourceRefToken(String sourceType, String sourceId, Long applyId, Long decisionId) {
        StringBuilder token = new StringBuilder(sourceType).append(':').append(sourceId);
        if (applyId != null) {
            token.append(":APPLY:").append(applyId);
        }
        if (decisionId != null) {
            token.append(":DECISION:").append(decisionId);
        }
        return token.toString();
    }

    private List<String> splitEvidence(String evidenceRef) {
        List<String> refs = new ArrayList<>();
        if (StringUtils.isBlank(evidenceRef)) {
            return refs;
        }
        for (String item : evidenceRef.split(";")) {
            if (StringUtils.isNotBlank(item)) {
                refs.add(item);
            }
        }
        return refs;
    }

    private String joinEvidence(List<String> refs) {
        Set<String> unique = new LinkedHashSet<>(refs);
        List<String> bounded = new ArrayList<>(unique);
        String joined = String.join(";", bounded);
        while (joined.length() > MAX_EVIDENCE_LENGTH && bounded.size() > 1) {
            bounded.remove(0);
            joined = String.join(";", bounded);
        }
        return joined;
    }

    private record NodeOutcome(RiskRelationNode node, boolean created) {
    }

    private record EdgeOutcome(RiskRelationEdge edge, boolean createdOrNewSource) {
    }
}
