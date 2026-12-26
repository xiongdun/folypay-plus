package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskListLabelSample;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 名单样本标签数据层。
 */
public interface RiskListLabelSampleMapper extends BaseMapperPlus<RiskListLabelSample, RiskListLabelSample> {

    @Select("select * from risk_list_label_sample where del_flag = '0' and hit_fact_id = #{hitFactId} "
        + "and sample_type = #{sampleType} and observation_time = #{observationTime}")
    RiskListLabelSample selectByUnique(@Param("hitFactId") Long hitFactId, @Param("sampleType") String sampleType,
                                       @Param("observationTime") LocalDateTime observationTime);
}
