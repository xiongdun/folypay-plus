package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.vo.RiskDecisionModelVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险决策模型调用证据数据层。
 */
public interface RiskDecisionModelMapper extends BaseMapperPlus<RiskDecisionModel, RiskDecisionModelVo> {

    /** 按模型版本和时间窗口查询调用证据，版本隔离。 */
    @Select("select * from risk_decision_model where model_version_id = #{modelVersionId} "
        + "and start_time >= #{windowStart} and start_time <= #{windowEnd} and del_flag = '0' "
        + "order by start_time asc, decision_model_id asc")
    List<RiskDecisionModel> selectByVersionAndWindow(@Param("modelVersionId") Long modelVersionId,
                                                     @Param("windowStart") LocalDateTime windowStart,
                                                     @Param("windowEnd") LocalDateTime windowEnd);

    /** 查询一次决策的全部模型调用证据，按调用顺序保留独立模型证据。 */
    @Select("select * from risk_decision_model where decision_id = #{decisionId} and del_flag = '0' "
        + "order by call_seq asc, decision_model_id asc")
    List<RiskDecisionModel> selectByDecisionId(@Param("decisionId") Long decisionId);
}
