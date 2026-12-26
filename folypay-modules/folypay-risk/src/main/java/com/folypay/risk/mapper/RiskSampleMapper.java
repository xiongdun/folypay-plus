package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.vo.RiskSampleVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 风险样本数据层。 */
public interface RiskSampleMapper extends BaseMapperPlus<RiskSample, RiskSampleVo> {

    @Select("select * from risk_sample where decision_id = #{decisionId} and del_flag = '0' "
        + "order by sample_id asc")
    List<RiskSample> selectByDecisionId(@Param("decisionId") Long decisionId);

    /** 按决策与样本类型幂等查询自动回流样本。 */
    @Select("select * from risk_sample where decision_id = #{decisionId} and sample_type = #{sampleType} "
        + "and del_flag = '0' limit 1")
    RiskSample selectByDecisionIdAndType(@Param("decisionId") Long decisionId,
                                         @Param("sampleType") String sampleType);
}
