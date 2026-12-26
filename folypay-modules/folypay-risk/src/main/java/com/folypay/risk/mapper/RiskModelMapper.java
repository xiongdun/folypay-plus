package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.vo.RiskModelVo;

/** 风险模型主档数据层。 */
public interface RiskModelMapper extends BaseMapperPlus<RiskModel, RiskModelVo> {

    /** 按永久唯一模型编码查询 */
    default RiskModel selectByCode(String modelCode) {
        return selectOne(QueryBuilder.lambda(RiskModel.class)
            .eq(RiskModel::getModelCode, modelCode)
            .build());
    }
}
