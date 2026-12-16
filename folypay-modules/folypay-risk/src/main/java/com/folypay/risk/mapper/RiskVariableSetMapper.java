package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.vo.RiskVariableSetVo;

/**
 * 风险变量集版本数据层。
 */
public interface RiskVariableSetMapper extends BaseMapperPlus<RiskVariableSet, RiskVariableSetVo> {

    /** 按变量集编码和版本查询 */
    default RiskVariableSet selectByVersion(String setCode, String versionNo) {
        return selectOne(QueryBuilder.lambda(RiskVariableSet.class)
            .eq(RiskVariableSet::getSetCode, setCode)
            .eq(RiskVariableSet::getVersionNo, versionNo)
            .build());
    }
}
