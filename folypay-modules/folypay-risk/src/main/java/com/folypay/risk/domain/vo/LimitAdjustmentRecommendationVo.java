package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** 基于行为评分的额度调整建议、LIMIT_ADJUST 决策关联及处置动作回执。 */
@Data
public class LimitAdjustmentRecommendationVo implements Serializable {
    /** INCREASE/MAINTAIN/DECREASE/FREEZE/UNFREEZE */
    private String recommendation;
    private String reason;
    private BigDecimal behaviorScore;
    private BigDecimal currentLimit;
    private BigDecimal usedAmount;
    private BigDecimal targetAmount;
    private String lineStatus;
    private String decisionRequestId;
    private Long decisionId;
    private String decisionStatus;
    private String decisionResult;
    private String actionType;
    private Long actionId;
    private String actionRequestId;
    private String approvalStatus;
    private String actionStatus;
    private String executionStatus;
    private Map<String, Object> evidence = new LinkedHashMap<>();
}
