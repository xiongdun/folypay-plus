package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.time.LocalDate;

/**
 * 首页统计按日分组的查询行。
 */
@Data
public class CreditDashboardDailyRow {

    private LocalDate statDate;

    private Long total;
}
