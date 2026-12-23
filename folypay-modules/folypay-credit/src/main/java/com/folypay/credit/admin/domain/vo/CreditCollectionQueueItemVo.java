package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 催收工作队列条目：逾期证据、金额、负责人、承诺还款与下次跟进。
 */
@Data
public class CreditCollectionQueueItemVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long loanContractId;

    private String billNo;

    private Long customerId;

    private BigDecimal principal;

    private String currency;

    private String loanStatus;

    private Integer overdueScheduleCount;

    private LocalDateTime earliestDueDate;

    private BigDecimal overdueAmount;

    private Long maxOverdueDays;

    private String caseStatus;

    private String ownerId;

    private String ownerName;

    private LocalDateTime assignedTime;

    private LocalDateTime nextFollowTime;

    private Integer caseVersion;

    private LocalDateTime latestPromiseDate;

    private LocalDateTime lastFollowTime;

    private LocalDateTime lastCollectionTime;
}
