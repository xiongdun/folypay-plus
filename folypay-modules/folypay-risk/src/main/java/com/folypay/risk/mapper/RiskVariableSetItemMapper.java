package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.vo.RiskVariableSetItemVo;

import java.util.List;

/**
 * 风险变量集明细数据层。
 */
public interface RiskVariableSetItemMapper extends BaseMapperPlus<RiskVariableSetItem, RiskVariableSetItemVo> {

    /** 查询引用固定变量版本的变量集明细 */
    default List<RiskVariableSetItem> selectByVariableVersionId(Long variableVersionId) {
        return selectList(QueryBuilder.lambda(RiskVariableSetItem.class)
            .eq(RiskVariableSetItem::getVariableVersionId, variableVersionId)
            .orderByAsc(RiskVariableSetItem::getItemId)
            .build());
    }

    /** 查询变量集固定变量明细 */
    default List<RiskVariableSetItem> selectBySetId(Long variableSetId) {
        return selectList(QueryBuilder.lambda(RiskVariableSetItem.class)
            .eq(RiskVariableSetItem::getVariableSetId, variableSetId)
            .orderByAsc(RiskVariableSetItem::getSortNo)
            .orderByAsc(RiskVariableSetItem::getItemId)
            .build());
    }
}
