package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 借据行为时点视图，可按事件发生时间确定性重算。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_behavior_view")
public class RiskBehaviorView extends BaseEntity {
    @TableId("behavior_id")
    private Long behaviorId;
    private Long customerId;
    private Long loanContractId;
    private LocalDateTime asOfTime;
    private LocalDateTime calculatedTime;
    private Integer eventCount;
    private Integer overdueCount;
    private Integer repaymentCount;
    private Integer collectionCount;
    private Integer lostContactCount;
    private String currentOverdueFlag;
    private BigDecimal repaidAmount;
    private BigDecimal remainingAmount;
    private Integer partialRepaymentCount;
    private Integer extensionCount;
    private Integer complaintCount;
    private Integer contactChangeCount;
    private BigDecimal behaviorScore;
    private String sourceEventIds;
    private String recalcReason;
    @Version
    private Integer version;
    @TableLogic
    private String delFlag;
}
