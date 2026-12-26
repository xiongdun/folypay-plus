package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskExternalCache;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 外部数据结果缓存数据层。
 */
public interface RiskExternalCacheMapper extends BaseMapperPlus<RiskExternalCache, RiskExternalCache> {

    /** 按缓存键查询唯一缓存记录。 */
    @Select("select * from risk_external_cache where cache_key = #{cacheKey} and del_flag = '0'")
    RiskExternalCache selectByCacheKey(@Param("cacheKey") String cacheKey);
}
