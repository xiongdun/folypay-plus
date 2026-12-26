package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskPostloanStrategy;
import org.apache.ibatis.annotations.Select;

/** 贷后策略主记录数据层。 */
public interface RiskPostloanStrategyMapper extends BaseMapperPlus<RiskPostloanStrategy, RiskPostloanStrategy> {
    @Select("select * from risk_postloan_strategy where strategy_code = #{strategyCode} and del_flag = '0' limit 1")
    RiskPostloanStrategy selectByCode(String strategyCode);
}
