package com.folypay.credit.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 催收绩效下钻案件明细，按权限脱敏客户与联系方式。 */
@Data
public class CollectionPerformanceDetailVo implements Serializable {
    private Long caseId;
    private String loanContractRef;
    private String customerRef;
    private String ownerId;
    private String ownerType;
    private String queueCode;
    private String caseStatus;
    private Integer overdueDays;
    private BigDecimal overdueAmount;
    private BigDecimal recoveredAmount;
    private long promiseCount;
    private long keptPromiseCount;
    private boolean complaintFlag;
    private String lastCollectionResult;
    private String contactMasked;
    private boolean sensitiveMasked;
}
