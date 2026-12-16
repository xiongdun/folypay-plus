package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 贷后处置效果样本，复用 risk_sample 表且不改变模型标签口径。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_sample")
public class RiskPostloanSample extends BaseEntity {
    @TableId("sample_id")
    private Long sampleId;
    private String sampleNo;
    private Long decisionId;
    private String sourceEventId;
    private Long actionId;
    private Long customerId;
    private String bizType;
    private Long bizId;
    private Long creditContractId;
    private Long loanContractId;
    private String sampleType;
    private LocalDateTime observationTime;
    private LocalDateTime observationStartTime;
    private LocalDateTime observationEndTime;
    private LocalDateTime performanceStartTime;
    private LocalDateTime performanceEndTime;
    private String pointInTimeStatus;
    private String sampleStatus;
    private String rejectFlag;
    private BigDecimal sampleWeight;
    private String channel;
    private String customerGroup;
    private String remark;
    @TableLogic
    private String delFlag;
}
