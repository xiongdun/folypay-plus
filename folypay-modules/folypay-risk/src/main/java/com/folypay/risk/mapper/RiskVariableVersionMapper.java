package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.vo.RiskVariableVersionVo;

import java.util.List;

/**
 * 风险变量版本数据层。
 */
public interface RiskVariableVersionMapper extends BaseMapperPlus<RiskVariableVersion, RiskVariableVersionVo> {

    /** 查询变量的全部历史版本 */
    default List<RiskVariableVersion> selectByVariableId(Long variableId) {
        return selectList(QueryBuilder.lambda(RiskVariableVersion.class)
            .eq(RiskVariableVersion::getVariableId, variableId)
            .orderByAsc(RiskVariableVersion::getVariableVersionId)
            .build());
    }

    /** 按变量和版本号查询 */
    default RiskVariableVersion selectByVersion(Long variableId, String versionNo) {
        return selectOne(QueryBuilder.lambda(RiskVariableVersion.class)
            .eq(RiskVariableVersion::getVariableId, variableId)
            .eq(RiskVariableVersion::getVersionNo, versionNo)
            .build());
    }
}
