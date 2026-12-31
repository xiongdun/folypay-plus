package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskPostloanStrategy;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/** 贷后策略主记录数据层。 */
public interface RiskPostloanStrategyMapper extends BaseMapperPlus<RiskPostloanStrategy, RiskPostloanStrategy> {
    @Select("select * from risk_postloan_strategy where strategy_code = #{strategyCode} and del_flag = '0' limit 1")
    RiskPostloanStrategy selectByCode(String strategyCode);

    /** 仅当当前冠军仍等于预期值时切换，保证多实例并发激活只有一个成功。 */
    @Update("update risk_postloan_strategy set current_version_id = #{newVersionId} "
        + "where strategy_id = #{strategyId} and del_flag = '0' and "
        + "((#{expectedVersionId} is null and current_version_id is null) or current_version_id = #{expectedVersionId})")
    int compareAndSwitchChampion(@Param("strategyId") Long strategyId,
                                 @Param("expectedVersionId") Long expectedVersionId,
                                 @Param("newVersionId") Long newVersionId);
}
