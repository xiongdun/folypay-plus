package com.folypay.credit.admin.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 催收队列表筛选与排序白名单参数。
 */
@Data
public class CreditCollectionQueueQueryBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long loanContractId;

    private Long customerId;

    private String billNo;

    private String ownerId;

    /**
     * OPEN/ASSIGNED/CLOSED/UNASSIGNED（未领取）。
     */
    private String caseStatus;

    /**
     * overdueDays / overdueAmount / nextFollowTime / promiseDate。
     */
    private String sortField;
}
