package com.folypay.risk.domain.vo;

import lombok.Data;

/**
 * 首页统计状态数量项。
 */
@Data
public class RiskDashboardCountVo {

    private String code;

    private String label;

    private long count;
}
