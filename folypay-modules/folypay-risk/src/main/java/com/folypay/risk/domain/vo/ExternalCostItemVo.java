package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 按数据源/节点/产品/渠道归因的成本项。 */
@Data
public class ExternalCostItemVo implements Serializable {
    private String dimension;
    private String key;
    private String label;
    private long callCount;
    private long actualCallCount;
    private long cacheHitCount;
    private long duplicateBlockedCount;
    private BigDecimal feeAmount = BigDecimal.ZERO;
    private BigDecimal savedAmount = BigDecimal.ZERO;
    private String billingMode = "";
}
