package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskRelationNode;
import org.apache.ibatis.annotations.Select;

/**
 * 风险关系网络节点数据层。
 */
public interface RiskRelationNodeMapper extends BaseMapperPlus<RiskRelationNode, RiskRelationNode> {

    /**
     * 按节点类型与哈希查询唯一节点。
     */
    @Select("select * from risk_relation_node where del_flag = '0' and node_type = #{nodeType} "
        + "and node_hash = #{nodeHash}")
    RiskRelationNode selectByTypeAndHash(String nodeType, String nodeHash);
}
