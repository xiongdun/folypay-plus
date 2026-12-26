package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCollectionAssignStrategy;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 催收分案策略数据层。 */
public interface CreditCollectionAssignStrategyMapper extends BaseMapperPlus<CreditCollectionAssignStrategy, CreditCollectionAssignStrategy> {
    @Select("select * from credit_collection_assign_strategy where strategy_status = 'ACTIVE' and del_flag = '0' "
        + "order by priority asc, effective_time desc, strategy_id desc")
    List<CreditCollectionAssignStrategy> selectActive();

    @Select("select * from credit_collection_assign_strategy where strategy_code = #{strategyCode} "
        + "and version_no = #{versionNo} and del_flag = '0' limit 1")
    CreditCollectionAssignStrategy selectByCodeAndVersion(@Param("strategyCode") String strategyCode,
                                                          @Param("versionNo") String versionNo);
}
