package com.folypay.credit.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 催收员/团队/委外机构绩效指标。 */
@Data
public class CollectionPerformanceVo implements Serializable {
    private String dimension;
    private String groupKey;
    private String groupName;
    private String ownerType;
    private long caseCount;
    private long activeCaseCount;
    private long closedCaseCount;
    private long contactedCaseCount;
    private long complaintCaseCount;
    private long promiseCount;
    private long keptPromiseCount;
    private long brokenPromiseCount;
    private BigDecimal contactRate = BigDecimal.ZERO;
    private BigDecimal promiseRate = BigDecimal.ZERO;
    private BigDecimal keptRate = BigDecimal.ZERO;
    private BigDecimal migrationRate = BigDecimal.ZERO;
    private BigDecimal complaintRate = BigDecimal.ZERO;
    private BigDecimal overdueAmount = BigDecimal.ZERO;
    private BigDecimal recoveredAmount = BigDecimal.ZERO;
    private BigDecimal recoveryRate = BigDecimal.ZERO;
    private BigDecimal averageHandleHours = BigDecimal.ZERO;
}
