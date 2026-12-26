package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 贷后风险预警，等级和状态轨迹追加保存。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_alert")
public class RiskAlert extends BaseEntity {
    @TableId("alert_id")
    private Long alertId;
    private String alertNo;
    private String sourceEventId;
    private Long decisionId;
    private Long customerId;
    private Long creditContractId;
    private Long loanContractId;
    private Long strategyId;
    private Long strategyVersionId;
    private String strategyVersion;
    private Long releaseId;
    private String alertType;
    private String previousLevel;
    private String alertLevel;
    private String previousStatus;
    private String alertStatus;
    private BigDecimal riskScore;
    private BigDecimal behaviorScore;
    @EncryptField
    private String evidenceData;
    private String levelHistory;
    private String statusHistory;
    private String alertCategory;
    private Long confirmedBy;
    private String confirmedByName;
    private LocalDateTime confirmedTime;
    private Long locatedBy;
    private String locatedByName;
    private LocalDateTime locatedTime;
    private String locatedReason;
    private String locatedVersion;
    private Long handledBy;
    private String handledByName;
    private LocalDateTime handledTime;
    private String handledAction;
    private Long recoveredBy;
    private String recoveredByName;
    private LocalDateTime recoveredTime;
    private String recoveredFlag;
    private String recoveredResult;
    private Long reviewedBy;
    private String reviewedByName;
    private LocalDateTime reviewedTime;
    private String reviewConclusion;
    private String closureHistory;
    private Long assigneeId;
    private LocalDateTime firstAlertTime;
    private LocalDateTime lastAlertTime;
    private LocalDateTime closedTime;
    private String lastChangeReason;
    private String remark;
    @TableLogic
    private String delFlag;
}
