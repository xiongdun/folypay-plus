package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 规则/名单/模型/变量贡献分析查询条件。 */
@Data
public class ContributionAnalysisQueryBo implements Serializable {
    private LocalDateTime fromDecisionTime;
    private LocalDateTime toDecisionTime;
    private LocalDateTime asOfTime;
    private Long productId;
    private String strategyVersion;
}
