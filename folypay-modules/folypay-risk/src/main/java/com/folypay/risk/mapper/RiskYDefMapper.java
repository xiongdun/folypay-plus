package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.vo.RiskYDefVo;
import org.apache.ibatis.annotations.Select;

/** 风险Y定义数据层。 */
public interface RiskYDefMapper extends BaseMapperPlus<RiskYDef, RiskYDefVo> {

    /** 按编码及版本号查询 */
    default RiskYDef selectByCodeAndVersion(String yCode, String versionNo) {
        return selectOne(QueryBuilder.lambda(RiskYDef.class)
            .eq(RiskYDef::getYCode, yCode)
            .eq(RiskYDef::getVersionNo, versionNo)
            .build());
    }

    /** 查询最新已发布的Y定义版本，用于自动样本观察期与表现期计算。 */
    @Select("select * from risk_y_def where y_status = 'PUBLISHED' and del_flag = '0' "
        + "order by y_def_id desc limit 1")
    RiskYDef selectLatestPublished();
}
