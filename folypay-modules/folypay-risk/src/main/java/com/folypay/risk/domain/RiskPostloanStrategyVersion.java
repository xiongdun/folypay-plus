package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 贷后策略版本及产品/逾期阶段/客群/行为分路由条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_postloan_strategy_version")
public class RiskPostloanStrategyVersion extends BaseEntity {
    @TableId("version_id")
    private Long versionId;
    private Long strategyId;
    private String versionNo;
    private String releaseMode;
    private BigDecimal grayPercentage;
    private String productCode;
    private String overdueStage;
    private String customerGroup;
    private BigDecimal minBehaviorScore;
    private BigDecimal maxBehaviorScore;
    private String definitionJson;
    private String versionStatus;
    private String artifactHash;
    private String submittedBy;
    private String approvedBy;
    private LocalDateTime approvedTime;
    private String approvalOpinion;
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private Long previousVersionId;
    private Integer priority;
    private String remark;
    @TableLogic
    private String delFlag;
}
