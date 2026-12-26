package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.vo.RiskAlertVo;
import org.apache.ibatis.annotations.Select;

/** 风险预警数据层。 */
public interface RiskAlertMapper extends BaseMapperPlus<RiskAlert, RiskAlertVo> {

    @Select("select count(*) from risk_alert where del_flag = '0' "
        + "and alert_status in ('OPEN','ESCALATED')")
    long countDashboardActive();
}
