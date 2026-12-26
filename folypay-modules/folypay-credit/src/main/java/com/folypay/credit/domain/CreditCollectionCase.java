package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 催收案件 credit_collection_case。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_collection_case")
public class CreditCollectionCase extends BaseEntity {
    @TableId("case_id")
    private Long caseId;
    private String caseNo;
    private Long loanContractId;
    private Long customerId;
    private Long applyId;
    private Long productId;
    private Long adminCaseId;
    private Integer overdueDays;
    private BigDecimal overdueAmount;
    private Integer remainingPeriods;
    private String regionCode;
    private String riskLevel;
    private BigDecimal behaviorScore;
    private String channel;
    private String caseStatus;
    private Integer priority;
    private String strategyVersion;
    private String queueCode;
    private String ownerId;
    private String ownerType;
    private LocalDateTime assignedTime;
    private LocalDateTime nextFollowTime;
    private LocalDateTime closedTime;
    @Version
    private Integer version;
    private String remark;
    @TableLogic
    private String delFlag;
}
