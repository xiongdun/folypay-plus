package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.domain.vo.RiskReviewTaskVo;
import org.apache.ibatis.annotations.Select;

/**
 * 风险人工复审任务数据层。
 */
public interface RiskReviewTaskMapper extends BaseMapperPlus<RiskReviewTask, RiskReviewTaskVo> {

    @Select("select count(*) from risk_review_task where del_flag = '0' "
        + "and task_status in ('PENDING','CLAIMED','IN_REVIEW','WAITING_SUPPLEMENT','PENDING_SECOND_REVIEW','TIMEOUT')")
    long countDashboardActive();
}
