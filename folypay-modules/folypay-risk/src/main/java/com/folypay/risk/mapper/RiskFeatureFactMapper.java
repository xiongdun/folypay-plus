package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskFeatureFact;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险特征事实数据层。
 */
public interface RiskFeatureFactMapper extends BaseMapperPlus<RiskFeatureFact, RiskFeatureFact> {

    /** 按幂等键查询事实。 */
    @Select("select * from risk_feature_fact where idempotency_key = #{idempotencyKey} and del_flag = '0'")
    RiskFeatureFact selectByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    /** 按主体、事实类型与时点窗口查询事实，同时截断事件时点与可用时点。 */
    @Select("select * from risk_feature_fact where del_flag = '0' and subject_type = #{subjectType} "
        + "and subject_hash = #{subjectHash} and fact_type = #{factType} "
        + "and event_time >= #{windowStart} and event_time <= #{observationTime} "
        + "and available_time <= #{observationTime} order by event_time asc, fact_id asc")
    List<RiskFeatureFact> selectWindow(@Param("subjectType") String subjectType,
                                       @Param("subjectHash") String subjectHash,
                                       @Param("factType") String factType,
                                       @Param("windowStart") LocalDateTime windowStart,
                                       @Param("observationTime") LocalDateTime observationTime);

    /** 按主体查询决策时点前已发生且已可用的全部事实，用于跨申请与关联主体特征。 */
    @Select("select * from risk_feature_fact where del_flag = '0' and subject_type = #{subjectType} "
        + "and subject_hash = #{subjectHash} and event_time <= #{decisionTime} "
        + "and available_time <= #{decisionTime} order by event_time asc, fact_id asc")
    List<RiskFeatureFact> selectBySubjectUntil(@Param("subjectType") String subjectType,
                                               @Param("subjectHash") String subjectHash,
                                               @Param("decisionTime") LocalDateTime decisionTime);

    /** 按来源查询事实，用于欺诈确认后回查同一决策关联的设备、联系人、账户等主体哈希。 */
    @Select("select * from risk_feature_fact where del_flag = '0' and source_type = #{sourceType} "
        + "and source_id = #{sourceId} order by fact_id asc")
    List<RiskFeatureFact> selectBySource(@Param("sourceType") String sourceType,
                                         @Param("sourceId") String sourceId);
}
