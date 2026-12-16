package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.rule.ConditionCanonicalizer;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.domain.RiskStrategyNode;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.vo.RiskStrategyNodeVo;
import com.folypay.risk.mapper.RiskStrategyNodeMapper;
import com.folypay.risk.service.IRiskStrategyNodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 风险策略版本节点快照服务实现。
 */
@Service
@RequiredArgsConstructor
public class RiskStrategyNodeServiceImpl implements IRiskStrategyNodeService {

    private static final Set<String> EDITABLE_STATUSES = Set.of("DRAFT", "VALIDATING", "REJECTED");
    private final RiskStrategyNodeMapper strategyNodeMapper;

    @Override
    public List<RiskStrategyNodeVo> queryByVersionId(Long strategyVersionId) {
        return MapstructUtils.convert(strategyNodeMapper.selectByVersionId(strategyVersionId), RiskStrategyNodeVo.class);
    }

    @Override
    public void replaceDraftSnapshot(RiskStrategyVersion version, CompiledStrategy compiledStrategy) {
        if (version == null || !EDITABLE_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("已审批或已发布版本的节点快照不可修改");
        }
        strategyNodeMapper.delete(QueryBuilder.lambda(RiskStrategyNode.class)
            .eq(RiskStrategyNode::getStrategyVersionId, version.getStrategyVersionId())
            .build());
        Map<String, List<StrategyEdge>> incoming = new java.util.LinkedHashMap<>();
        for (StrategyEdge edge : compiledStrategy.edges()) {
            incoming.computeIfAbsent(edge.toNodeId(), ignored -> new ArrayList<>()).add(edge);
        }
        for (int index = 0; index < compiledStrategy.topologicalOrder().size(); index++) {
            String nodeCode = compiledStrategy.topologicalOrder().get(index);
            StrategyNode node = compiledStrategy.nodes().stream()
                .filter(item -> item.nodeId().equals(nodeCode)).findFirst().orElseThrow();
            List<StrategyEdge> upstream = incoming.getOrDefault(nodeCode, List.of());
            RiskStrategyNode entity = new RiskStrategyNode();
            entity.setStrategyNodeId(IdWorker.getId());
            entity.setStrategyVersionId(version.getStrategyVersionId());
            entity.setNodeCode(nodeCode);
            entity.setNodeName(nodeCode);
            entity.setNodeType(node.nodeType());
            entity.setNodeSeq(index);
            entity.setUpstreamCodes(JsonUtils.toJsonString(upstream.stream().map(StrategyEdge::fromNodeId).toList()));
            entity.setRouteCondition(JsonUtils.toJsonString(upstream.stream().map(edge -> Map.of(
                "fromNodeId", edge.fromNodeId(),
                "condition", edge.condition() == null ? "" : ConditionCanonicalizer.canonicalize(edge.condition())
            )).toList()));
            entity.setConfigJson(JsonUtils.toJsonString(node.configuration()));
            entity.setOutputConfig("{}");
            entity.setRuleArtifactHash(compiledStrategy.artifactHash());
            entity.setNodeStatus("ENABLED");
            strategyNodeMapper.insert(entity);
        }
    }
}
