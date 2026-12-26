package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 回放与原决策差异样本，包含结论、额度、期限、利率、原因码及贷后表现对比。 */
@Data
public class BatchReplayDiffSampleVo implements Serializable {
    private Long decisionId;
    private String replayStatus;
    private String originalResult;
    private String replayedResult;
    private boolean resultChanged;
    private BigDecimal originalAmount;
    private BigDecimal replayedAmount;
    private BigDecimal amountDiff;
    private Integer originalTerm;
    private Integer replayedTerm;
    private Integer termDiff;
    private BigDecimal originalRate;
    private BigDecimal replayedRate;
    private BigDecimal rateDiff;
    private List<String> originalReasonCodes = new ArrayList<>();
    private List<String> replayedReasonCodes = new ArrayList<>();
    private boolean reasonCodeChanged;
    private List<String> differences = new ArrayList<>();
    private boolean postloanMature;
    private Boolean postloanBad;
    private String postloanStatus;
}
