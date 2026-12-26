package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 预算接近或越限告警。 */
@Data
public class BudgetAlertVo implements Serializable {
    private Long budgetId;
    private String datasourceCode;
    private Long productId;
    private LocalDate budgetDate;
    private String budgetStatus;
    private String alertLevel;
    private long usedCount;
    private long quotaLimit;
    private BigDecimal costAmount = BigDecimal.ZERO;
    private BigDecimal costLimit = BigDecimal.ZERO;
    private BigDecimal usageRatio = BigDecimal.ZERO;
    private String message;
}
