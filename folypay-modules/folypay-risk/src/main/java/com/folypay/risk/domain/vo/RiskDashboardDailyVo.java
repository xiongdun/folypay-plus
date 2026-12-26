package com.folypay.risk.domain.vo;

import lombok.Data;

/**
 * 首页统计每日数量项。
 */
@Data
public class RiskDashboardDailyVo {

    private String date;

    private long count;
}
