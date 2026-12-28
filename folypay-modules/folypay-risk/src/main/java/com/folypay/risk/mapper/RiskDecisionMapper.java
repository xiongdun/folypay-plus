package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.vo.RiskDashboardCountRow;
import com.folypay.risk.domain.vo.RiskDashboardDailyRow;
import com.folypay.risk.domain.vo.RiskDecisionVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险决策数据层。
 */
public interface RiskDecisionMapper extends BaseMapperPlus<RiskDecision, RiskDecisionVo> {

    @Select("select risk_result as status, count(*) as total from risk_decision "
        + "where del_flag = '0' and archive_status = 'ONLINE' and risk_result is not null group by risk_result")
    List<RiskDashboardCountRow> selectDashboardResultCounts();

    @Select("select risk_result as status, count(*) as total from risk_decision "
        + "where del_flag = '0' and archive_status = 'ONLINE' and risk_result is not null "
        + "and create_time >= #{beginTime} and create_time < #{endTime} group by risk_result")
    List<RiskDashboardCountRow> selectDashboardMonthlyCounts(@Param("beginTime") LocalDateTime beginTime,
                                                             @Param("endTime") LocalDateTime endTime);

    @Select("select cast(create_time as date) as stat_date, count(*) as total from risk_decision "
        + "where del_flag = '0' and archive_status = 'ONLINE' "
        + "and create_time >= #{beginTime} and create_time < #{endTime} "
        + "group by cast(create_time as date) order by stat_date")
    List<RiskDashboardDailyRow> selectDashboardDailyCounts(@Param("beginTime") LocalDateTime beginTime,
                                                           @Param("endTime") LocalDateTime endTime);

    /** 按发布与决策时点查询决策记录，供护栏自动采集。 */
    default List<RiskDecision> selectByReleaseAndTime(Long releaseId, LocalDateTime startTime,
                                                      LocalDateTime endTime) {
        return selectList(QueryBuilder.lambda(RiskDecision.class)
            .eq(RiskDecision::getReleaseId, releaseId)
            .ge(startTime != null, RiskDecision::getDecisionTime, startTime)
            .le(endTime != null, RiskDecision::getDecisionTime, endTime)
            .orderByAsc(RiskDecision::getDecisionId)
            .build());
    }

    /** 查询需要恢复执行的异步决策：待执行、可重试失败或滞留处理中。 */
    @Select("select * from risk_decision where del_flag = '0' and archive_status = 'ONLINE' and final_flag = 'N' "
        + "and ((process_status in ('PENDING', 'WAITING_DATA') and request_time <= #{dueBefore}) "
        + "or (process_status = 'FAIL' and attempt_no < #{maxAttempts}) "
        + "or (process_status = 'PROCESSING' and (start_time is null or start_time < #{recoverableBefore}))) "
        + "order by decision_id limit #{limit}")
    List<RiskDecision> selectRecoverable(@Param("dueBefore") LocalDateTime dueBefore,
                                         @Param("recoverableBefore") LocalDateTime recoverableBefore,
                                         @Param("maxAttempts") int maxAttempts,
                                         @Param("limit") int limit);
}
