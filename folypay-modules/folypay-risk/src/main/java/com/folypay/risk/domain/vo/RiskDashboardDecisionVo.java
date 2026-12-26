package com.folypay.risk.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 风险决策首页仪表盘数据。
 */
@Data
public class RiskDashboardDecisionVo {

    /** 风险决策结果分布。 */
    private List<RiskDashboardCountVo> resultCounts;

    /** 所选月份风险决策结果构成。 */
    private List<RiskDashboardCountVo> monthlyCounts;

    /** 所选日期区间每日决策量。 */
    private List<RiskDashboardDailyVo> dailyTrend;
}
