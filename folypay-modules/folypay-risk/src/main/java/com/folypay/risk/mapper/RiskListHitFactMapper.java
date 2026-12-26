package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskListHitFact;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 名单原始命中事实数据层。
 */
public interface RiskListHitFactMapper extends BaseMapperPlus<RiskListHitFact, RiskListHitFact> {

    @Select("select * from risk_list_hit_fact where del_flag = '0' and idempotency_key = #{idempotencyKey}")
    RiskListHitFact selectByIdempotencyKey(String idempotencyKey);

    /**
     * 按主体查询决策时点之前发生且已可用的命中原��事实。
     */
    @Select("select * from risk_list_hit_fact where del_flag = '0' and subject_type = #{subjectType} "
        + "and subject_hash = #{subjectHash} and hit_time <= #{asOf} "
        + "and (available_time is null or available_time <= #{asOf}) "
        + "order by hit_time asc, hit_fact_id asc")
    List<RiskListHitFact> selectBySubjectUntil(@Param("subjectType") String subjectType,
                                               @Param("subjectHash") String subjectHash,
                                               @Param("asOf") LocalDateTime asOf);
}
