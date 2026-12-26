package com.folypay.mall.domain.vo;

import lombok.Data;

import java.time.LocalDate;

/**
 * 首页统计按日分组的查询行。
 */
@Data
public class MallDashboardDailyRow {

    private LocalDate statDate;

    private Long total;
}
