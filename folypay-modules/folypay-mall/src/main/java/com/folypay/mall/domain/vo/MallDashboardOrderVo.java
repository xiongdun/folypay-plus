package com.folypay.mall.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 商城订单首页仪表盘数据。
 */
@Data
public class MallDashboardOrderVo {

    /** 订单状态分布。 */
    private List<MallDashboardCountVo> statusCounts;

    /** 所选月份订单状态构成。 */
    private List<MallDashboardCountVo> monthlyCounts;

    /** 所选日期区间每日订单量。 */
    private List<MallDashboardDailyVo> dailyTrend;

    /** 待处理订单数量（待授信、已授信待交付、放款处理中）。 */
    private long pendingCount;
}
