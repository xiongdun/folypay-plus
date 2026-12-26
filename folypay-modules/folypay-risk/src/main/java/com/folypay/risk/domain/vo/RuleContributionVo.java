package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 单条规则命中、独占拒绝、后续表现与重叠冗余分析。 */
@Data
public class RuleContributionVo implements Serializable {
    private String ruleCode;
    private String ruleName;
    private String ruleSetCode;
    private String mutexGroup;
    private long hitCount;
    private BigDecimal hitRate = BigDecimal.ZERO;
    private long exclusiveRejectCount;
    private BigDecimal rejectContributionRate = BigDecimal.ZERO;
    private BigDecimal subsequentBadRate = BigDecimal.ZERO;
    private long overlapCount;
    private List<String> overlapRuleCodes = new ArrayList<>();
    private boolean redundantFlag;
    private String conflictHint;
}
