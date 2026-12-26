package com.folypay.credit.admin.domain.vo;

import lombok.Data;

/**
 * 首页统计状态数量项。
 */
@Data
public class CreditDashboardCountVo {

    private String code;

    private String label;

    private long count;
}
