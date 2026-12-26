package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskFeatureValue;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险特征值快照数据层。
 */
public interface RiskFeatureValueMapper extends BaseMapperPlus<RiskFeatureValue, RiskFeatureValue> {

    /** 查询唯一观察时点快照。 */
    @Select("select * from risk_feature_value where del_flag = '0' and variable_code = #{variableCode} "
        + "and variable_version = #{variableVersion} and subject_type = #{subjectType} "
        + "and subject_hash = #{subjectHash} and observation_time = #{observationTime}")
    RiskFeatureValue selectUnique(@Param("variableCode") String variableCode,
                                  @Param("variableVersion") String variableVersion,
                                  @Param("subjectType") String subjectType,
                                  @Param("subjectHash") String subjectHash,
                                  @Param("observationTime") LocalDateTime observationTime);

    /** 按固定离线数据版本做时点查询。 */
    @Select("select * from risk_feature_value where del_flag = '0' and variable_code = #{variableCode} "
        + "and variable_version = #{variableVersion} and subject_type = #{subjectType} "
        + "and subject_hash = #{subjectHash} and observation_time <= #{asOf} and available_time <= #{asOf} "
        + "and (#{dataVersion} = '' or offline_data_version = #{dataVersion}) "
        + "order by observation_time desc limit 1")
    RiskFeatureValue selectPointInTime(@Param("variableCode") String variableCode,
                                       @Param("variableVersion") String variableVersion,
                                       @Param("subjectType") String subjectType,
                                       @Param("subjectHash") String subjectHash,
                                       @Param("dataVersion") String dataVersion,
                                       @Param("asOf") LocalDateTime asOf);

    /** 时点查询：只返回观察时点和可用时点均不晚于查询时点的快照。 */
    @Select("select * from risk_feature_value where del_flag = '0' and variable_code = #{variableCode} "
        + "and variable_version = #{variableVersion} and subject_type = #{subjectType} "
        + "and subject_hash = #{subjectHash} and observation_time <= #{asOf} and available_time <= #{asOf} "
        + "order by observation_time desc")
    List<RiskFeatureValue> selectAsOf(@Param("variableCode") String variableCode,
                                      @Param("variableVersion") String variableVersion,
                                      @Param("subjectType") String subjectType,
                                      @Param("subjectHash") String subjectHash,
                                      @Param("asOf") LocalDateTime asOf);
}
