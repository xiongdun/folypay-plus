package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.vo.RiskStrategyVersionVo;

import java.util.List;

/**
 * 风险策略版本数据层。
 */
public interface RiskStrategyVersionMapper extends BaseMapperPlus<RiskStrategyVersion, RiskStrategyVersionVo> {

    /** 查询策略全部历史版本 */
    default List<RiskStrategyVersion> selectByStrategyId(Long strategyId) {
        return selectList(QueryBuilder.lambda(RiskStrategyVersion.class)
            .eq(RiskStrategyVersion::getStrategyId, strategyId)
            .orderByAsc(RiskStrategyVersion::getStrategyVersionId)
            .build());
    }

    /** 查询引用固定变量集版本的全部策略版本 */
    default List<RiskStrategyVersion> selectByVariableSet(Long variableSetId, String variableSetVersion) {
        return selectList(QueryBuilder.lambda(RiskStrategyVersion.class)
            .eq(RiskStrategyVersion::getVariableSetId, variableSetId)
            .eq(RiskStrategyVersion::getVariableSetVersion, variableSetVersion)
            .orderByAsc(RiskStrategyVersion::getStrategyVersionId)
            .build());
    }

    /** 按策略及版本号查询 */
    default RiskStrategyVersion selectByVersion(Long strategyId, String versionNo) {
        return selectOne(QueryBuilder.lambda(RiskStrategyVersion.class)
            .eq(RiskStrategyVersion::getStrategyId, strategyId)
            .eq(RiskStrategyVersion::getVersionNo, versionNo)
            .build());
    }
}
