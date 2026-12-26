package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 催收结果与预警、处置、样本及策略客群的关联。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_collection_outcome")
public class RiskCollectionOutcome extends BaseEntity {
    @TableId("outcome_id")
    private Long outcomeId;
    private String eventId;
    private Long alertId;
    private Long actionId;
    private Long sampleId;
    private Long customerId;
    private Long loanContractId;
    private String strategyVersion;
    private String channel;
    private String customerGroup;
    private String collectionType;
    private String collectionResult;
    private LocalDateTime promiseTime;
    private LocalDateTime occurredTime;
    private String resultSnapshot;
    private LocalDateTime observationEndTime;
    private String maturityStatus;
    private LocalDateTime maturedTime;
    private BigDecimal preRiskScore;
    private BigDecimal postRiskScore;
    private BigDecimal recoveredAmount;
    private BigDecimal overdueAmount;
    @TableLogic
    private String delFlag;
}
