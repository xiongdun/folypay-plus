package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskVariableLineage;
import com.folypay.risk.domain.vo.RiskVariableLineageVo;

import java.util.List;

/**
 * 风险变量血缘数据层。
 */
public interface RiskVariableLineageMapper extends BaseMapperPlus<RiskVariableLineage, RiskVariableLineageVo> {

    /** 按统一顺序读取血缘图 */
    default List<RiskVariableLineage> selectGraph() {
        return selectList(QueryBuilder.lambda(RiskVariableLineage.class)
            .orderByAsc(RiskVariableLineage::getLineageId)
            .build());
    }
}
