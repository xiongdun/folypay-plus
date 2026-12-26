package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 催收处置观察期成熟效果汇总，按策略版本、渠道与客群分组。 */
@Data
public class CollectionEffectSummaryVo implements Serializable {
    private String strategyVersion;
    private String channel;
    private String customerGroup;
    private long totalCount;
    private long maturedCount;
    private long observingCount;
    private long promiseKeptCount;
    private long promiseBrokenCount;
    private long lostContactCount;
    private long complaintCount;
    private BigDecimal recoveredAmount = BigDecimal.ZERO;
    private BigDecimal overdueAmount = BigDecimal.ZERO;
    private BigDecimal recoveryRate = BigDecimal.ZERO;
    private BigDecimal avgPreRiskScore;
    private BigDecimal avgPostRiskScore;
    private BigDecimal avgRiskChange;
}
