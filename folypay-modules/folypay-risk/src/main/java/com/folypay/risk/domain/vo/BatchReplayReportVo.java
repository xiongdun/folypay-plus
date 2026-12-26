package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 隔离批量回放报告，只读历史快照与历史制品，不影响生产数据。 */
@Data
public class BatchReplayReportVo implements Serializable {
    private String replayMode = "ISOLATED_HISTORICAL";
    private boolean externalDataQueried;
    private boolean productionAffected;
    private LocalDateTime fromDecisionTime;
    private LocalDateTime toDecisionTime;
    private String candidateStrategyVersion;
    private String candidateModelVersion;
    private long totalCount;
    private long consistentCount;
    private long diffCount;
    private BigDecimal originalPassRate = BigDecimal.ZERO;
    private BigDecimal replayedPassRate = BigDecimal.ZERO;
    private long postloanMatureCount;
    private long postloanBadCount;
    private BigDecimal postloanBadRate = BigDecimal.ZERO;
    private List<BatchReplayDiffSampleVo> diffSamples = new ArrayList<>();
}
