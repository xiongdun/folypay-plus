package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 记录一次外部数据调用或缓存命中的成本归因参数。 */
@Data
public class ExternalCostCallBo implements Serializable {
    private Long decisionId;
    private Long productId;
    private String channelCode;
    private String strategyNodeId;
    private String nodeCode;
    private String datasourceCode;
    private String billingMode;
    private String requestKey;
    private boolean cacheHit;
    private BigDecimal feeAmount;
    private BigDecimal savedAmount;
    private String currency;
    private LocalDateTime callTime;
}
