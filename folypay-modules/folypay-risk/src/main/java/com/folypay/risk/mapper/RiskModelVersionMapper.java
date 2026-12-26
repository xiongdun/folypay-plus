package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.vo.RiskModelVersionVo;

import java.util.List;

/** 风险模型版本数据层。 */
public interface RiskModelVersionMapper extends BaseMapperPlus<RiskModelVersion, RiskModelVersionVo> {

    /** 按模型及版本号查询 */
    default RiskModelVersion selectByModelAndVersion(Long modelId, String versionNo) {
        return selectOne(QueryBuilder.lambda(RiskModelVersion.class)
            .eq(RiskModelVersion::getModelId, modelId)
            .eq(RiskModelVersion::getVersionNo, versionNo)
            .build());
    }

    /** 查询引用固定变量集版本的全部模型版本 */
    default List<RiskModelVersion> selectByVariableSet(Long variableSetId, String variableSetVersion) {
        return selectList(QueryBuilder.lambda(RiskModelVersion.class)
            .eq(RiskModelVersion::getVariableSetId, variableSetId)
            .eq(RiskModelVersion::getVariableSetVersion, variableSetVersion)
            .orderByAsc(RiskModelVersion::getModelVersionId)
            .build());
    }
}
