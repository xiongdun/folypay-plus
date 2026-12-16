package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.vo.RiskVariableVo;

/**
 * 风险变量定义数据层。
 */
public interface RiskVariableMapper extends BaseMapperPlus<RiskVariable, RiskVariableVo> {

    /** 按永久唯一编码查询变量 */
    default RiskVariable selectByCode(String variableCode) {
        return selectOne(QueryBuilder.lambda(RiskVariable.class)
            .eq(RiskVariable::getVariableCode, variableCode)
            .build());
    }
}
