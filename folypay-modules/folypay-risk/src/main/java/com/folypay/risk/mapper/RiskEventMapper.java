package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.vo.RiskEventVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险事件数据层。
 */
public interface RiskEventMapper extends BaseMapperPlus<RiskEvent, RiskEventVo> {

    @Select("select * from risk_event where loan_contract_id = #{loanContractId} and del_flag = '0' "
        + "and occurred_time <= #{asOf} order by occurred_time asc, event_record_id asc")
    List<RiskEvent> selectByLoanContractUntil(@Param("loanContractId") Long loanContractId,
                                              @Param("asOf") LocalDateTime asOf);
}
