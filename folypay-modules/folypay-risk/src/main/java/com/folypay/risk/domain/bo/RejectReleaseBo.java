package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 拒绝申请经批准抽样放行或进入低额挑战流程的业务对象。 */
@Data
public class RejectReleaseBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 被拒绝决策ID */
    private Long decisionId;
    /** 审批流水号 */
    private String approvalNo;
    /** 审批人ID */
    private Long approvedBy;
    /** 放行原因 */
    private String releaseReason;
    /** 批准抽样比例(0至1) */
    private BigDecimal samplingRate;
    /** 白名单决策ID */
    private List<Long> whitelistDecisionIds = new ArrayList<>();
    /** 白名单客户ID */
    private List<Long> whitelistCustomerIds = new ArrayList<>();
    /** 进入低额挑战流程标志 */
    private Boolean lowAmountChallenge;
    /** 挑战放行金额上限 */
    private BigDecimal lowAmountLimit;
}
