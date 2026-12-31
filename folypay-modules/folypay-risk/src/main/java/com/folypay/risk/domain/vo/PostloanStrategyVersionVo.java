package com.folypay.risk.domain.vo;

import lombok.Data;

import com.folypay.risk.core.postloan.PostloanPolicyDefinition;
import com.folypay.risk.domain.RiskPostloanStrategyLifecycle;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 贷后策略版本视图。 */
@Data
public class PostloanStrategyVersionVo implements Serializable {
    private Long versionId;
    private Long strategyId;
    private String strategyCode;
    private String strategyName;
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
    private Boolean currentChampion;
    private Long dependentChampionVersionId;
    private Boolean structuredDefinition;
    private PostloanPolicyDefinition decodedDefinition;
    private List<RiskPostloanStrategyLifecycle> lifecycle;
    private Map<String, Object> championChangeSummary;
}
