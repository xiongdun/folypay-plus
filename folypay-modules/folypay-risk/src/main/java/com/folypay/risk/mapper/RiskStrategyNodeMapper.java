package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskStrategyNode;
import com.folypay.risk.domain.vo.RiskStrategyNodeVo;

import java.util.List;

/**
 * 风险策略版本节点快照数据层。
 */
public interface RiskStrategyNodeMapper extends BaseMapperPlus<RiskStrategyNode, RiskStrategyNodeVo> {

    /** 按拓扑顺序查询版本节点 */
    default List<RiskStrategyNode> selectByVersionId(Long strategyVersionId) {
        return selectList(QueryBuilder.lambda(RiskStrategyNode.class)
            .eq(RiskStrategyNode::getStrategyVersionId, strategyVersionId)
            .orderByAsc(RiskStrategyNode::getNodeSeq)
            .orderByAsc(RiskStrategyNode::getStrategyNodeId)
            .build());
    }
}
