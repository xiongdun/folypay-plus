package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.vo.RiskDecisionFeatureVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 风险决策变量快照数据层。
 */
public interface RiskDecisionFeatureMapper extends BaseMapperPlus<RiskDecisionFeature, RiskDecisionFeatureVo> {

    @Select("select * from risk_decision_feature where decision_id = #{decisionId} and del_flag = '0'")
    List<RiskDecisionFeature> selectByDecisionId(@Param("decisionId") Long decisionId);
}
