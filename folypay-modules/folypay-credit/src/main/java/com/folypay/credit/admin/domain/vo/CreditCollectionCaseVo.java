package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 催收案件领取视图。
 */
@Data
public class CreditCollectionCaseVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long caseId;

    private Long loanContractId;

    private String status;

    private String ownerId;

    private String ownerName;

    private LocalDateTime assignedTime;

    private LocalDateTime nextFollowTime;

    private Integer version;

    private LocalDateTime updateTime;
}
