package com.folypay.credit.admin.domain.vo;

import lombok.Data;

/**
 * 首页统计每日数量项。
 */
@Data
public class CreditDashboardDailyVo {

    private String date;

    private long count;
}
