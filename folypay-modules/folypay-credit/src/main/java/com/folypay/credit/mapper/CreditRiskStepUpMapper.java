package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditRiskStepUp;
import com.folypay.credit.domain.vo.CreditRiskStepUpVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 风险触发加验指令数据层。 */
public interface CreditRiskStepUpMapper extends BaseMapperPlus<CreditRiskStepUp, CreditRiskStepUpVo> {

    @Select("select * from credit_risk_step_up where request_id = #{requestId} and del_flag = '0' limit 1")
    CreditRiskStepUp selectByRequestId(@Param("requestId") String requestId);

    @Select("select * from credit_risk_step_up where apply_id = #{applyId} and del_flag = '0' "
        + "order by step_up_id asc")
    List<CreditRiskStepUp> selectByApplyId(@Param("applyId") Long applyId);

    @Select("select * from credit_risk_step_up where apply_id = #{applyId} and decision_id = #{decisionId} "
        + "and verification_type = #{verificationType} and del_flag = '0' order by step_up_id desc limit 1")
    CreditRiskStepUp selectLatestByDecisionAndType(@Param("applyId") Long applyId,
                                                   @Param("decisionId") Long decisionId,
                                                   @Param("verificationType") String verificationType);
}
