package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskRelationEdge;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 风险关系网络边数据层。
 */
public interface RiskRelationEdgeMapper extends BaseMapperPlus<RiskRelationEdge, RiskRelationEdge> {

    /**
     * 按源节点、目标节点与关系类型查询唯一关系边。
     */
    @Select("select * from risk_relation_edge where del_flag = '0' and source_node_id = #{sourceNodeId} "
        + "and target_node_id = #{targetNodeId} and relation_type = #{relationType}")
    RiskRelationEdge selectBySourceTargetRelation(@Param("sourceNodeId") Long sourceNodeId,
                                                  @Param("targetNodeId") Long targetNodeId,
                                                  @Param("relationType") String relationType);

    /**
     * 查询与指定节点集合相连的全部边（有向边按无向遍历使用）。
     */
    @Select("""
        <script>
        select * from risk_relation_edge where del_flag = '0'
        and (source_node_id in
        <foreach collection="nodeIds" item="nodeId" open="(" separator="," close=")">#{nodeId}</foreach>
        or target_node_id in
        <foreach collection="nodeIds" item="nodeId" open="(" separator="," close=")">#{nodeId}</foreach>)
        order by edge_id
        </script>
        """)
    List<RiskRelationEdge> selectConnected(@Param("nodeIds") Collection<Long> nodeIds);
}
