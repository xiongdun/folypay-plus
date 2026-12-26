package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 版本化风控业务漏斗看板结果。 */
@Data
public class FunnelDashboardVo implements Serializable {
    private long totalCount;
    private long passCount;
    private long rejectCount;
    private long manualCount;
    private long supplementCount;
    private long waitingCount;
    private long failedCount;
    private BigDecimal passRate = BigDecimal.ZERO;
    private BigDecimal rejectRate = BigDecimal.ZERO;
    private BigDecimal manualRate = BigDecimal.ZERO;
    private BigDecimal supplementRate = BigDecimal.ZERO;
    private BigDecimal waitingRate = BigDecimal.ZERO;
    private BigDecimal failureRate = BigDecimal.ZERO;
    private BigDecimal averageCostMs = BigDecimal.ZERO;
    private List<FunnelStageVo> funnelStages = new ArrayList<>();
    private List<FunnelTrendPointVo> trend = new ArrayList<>();
    private ReviewBacklogVo reviewBacklog = new ReviewBacklogVo();
}
