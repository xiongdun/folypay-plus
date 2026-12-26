package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 漏斗趋势点。 */
@Data
public class FunnelTrendPointVo implements Serializable {
    private String bucket;
    private long totalCount;
    private long passCount;
    private long rejectCount;
    private long manualCount;
    private long supplementCount;
    private long waitingCount;
    private long failedCount;
    private BigDecimal passRate = BigDecimal.ZERO;
    private BigDecimal passRateChange = BigDecimal.ZERO;
    private BigDecimal averageCostMs = BigDecimal.ZERO;
}
