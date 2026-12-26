package com.folypay.mall.domain.vo;

import lombok.Data;

/**
 * 首页统计按状态分组的查询行。
 */
@Data
public class MallDashboardCountRow {

    private String status;

    private Long total;
}
