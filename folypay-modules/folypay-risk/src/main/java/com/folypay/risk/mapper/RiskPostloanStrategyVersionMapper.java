package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 贷后策略版本数据层。 */
public interface RiskPostloanStrategyVersionMapper extends BaseMapperPlus<RiskPostloanStrategyVersion, RiskPostloanStrategyVersion> {
    @Select("select * from risk_postloan_strategy_version where strategy_id = #{strategyId} "
        + "and version_no = #{versionNo} and del_flag = '0' limit 1")
    RiskPostloanStrategyVersion selectByStrategyAndVersion(@Param("strategyId") Long strategyId,
                                                           @Param("versionNo") String versionNo);

    @Select("select * from risk_postloan_strategy_version where version_status = 'PUBLISHED' and del_flag = '0' "
        + "order by priority asc, effective_time desc, version_id desc")
    List<RiskPostloanStrategyVersion> selectPublished();
}
