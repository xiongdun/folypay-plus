package com.folypay.credit.admin.domain.vo;

import lombok.Data;

/**
 * 首页统计按状态分组的查询行。
 */
@Data
public class CreditDashboardCountRow {

    private String status;

    private Long total;
}
