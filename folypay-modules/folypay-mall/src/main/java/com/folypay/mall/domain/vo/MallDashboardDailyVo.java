package com.folypay.mall.domain.vo;

import lombok.Data;

/**
 * 首页统计每日数量项。
 */
@Data
public class MallDashboardDailyVo {

    private String date;

    private long count;
}
