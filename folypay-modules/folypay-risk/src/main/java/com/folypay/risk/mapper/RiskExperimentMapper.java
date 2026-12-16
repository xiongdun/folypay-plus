package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.vo.RiskExperimentVo;

/**
 * 风险冠军挑战者实验数据层。
 */
public interface RiskExperimentMapper extends BaseMapperPlus<RiskExperiment, RiskExperimentVo> {

    /** 按唯一实验编码查询 */
    default RiskExperiment selectByCode(String experimentCode) {
        return selectOne(QueryBuilder.lambda(RiskExperiment.class)
            .eq(RiskExperiment::getExperimentCode, experimentCode)
            .build());
    }
}
