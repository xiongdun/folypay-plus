package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.vo.RiskSampleLabelVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 风险样本标签数据层。 */
public interface RiskSampleLabelMapper extends BaseMapperPlus<RiskSampleLabel, RiskSampleLabelVo> {

    @Select("select * from risk_sample_label where sample_id = #{sampleId} and del_flag = '0' "
        + "order by label_version desc, label_id desc limit 1")
    RiskSampleLabel selectLatestBySampleId(@Param("sampleId") Long sampleId);

    @Select("select * from risk_sample_label where sample_id = #{sampleId} and y_def_id = #{yDefId} "
        + "and del_flag = '0' order by label_version desc, label_id desc limit 1")
    RiskSampleLabel selectLatestBySampleAndYDef(@Param("sampleId") Long sampleId,
                                                @Param("yDefId") Long yDefId);

    @Select("select * from risk_sample_label where del_flag = '0' "
        + "and label_status in ('IMMATURE','INDETERMINATE','GREY') order by label_id asc limit #{limit}")
    List<RiskSampleLabel> selectPendingCalculation(@Param("limit") int limit);
}
