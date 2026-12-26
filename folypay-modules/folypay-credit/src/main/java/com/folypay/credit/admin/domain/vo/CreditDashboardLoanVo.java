package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 用信管理首页仪表盘数据。
 */
@Data
public class CreditDashboardLoanVo {

    /** 用信业务状态分布。 */
    private List<CreditDashboardCountVo> statusCounts;

    /** 所选月份用信业务状态构成。 */
    private List<CreditDashboardCountVo> monthlyCounts;

    /** 所选日期区间每日用信申请量。 */
    private List<CreditDashboardDailyVo> dailyTrend;

    /** 待放款用信申请数量。 */
    private long pendingLoanCount;
}
