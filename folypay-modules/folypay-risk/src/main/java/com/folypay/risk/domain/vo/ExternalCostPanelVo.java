package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 外部数据成本归因、缓存拦截、预算告警与 ROI 面板。 */
@Data
public class ExternalCostPanelVo implements Serializable {
    private LocalDateTime fromTime;
    private LocalDateTime toTime;
    private long totalCallCount;
    private long actualCallCount;
    private long cacheHitCount;
    private long duplicateBlockedCount;
    private long decisionCount;
    private BigDecimal totalFee = BigDecimal.ZERO;
    private BigDecimal savedFee = BigDecimal.ZERO;
    private BigDecimal averageCostPerDecision = BigDecimal.ZERO;
    private List<ExternalCostItemVo> byDatasource = new ArrayList<>();
    private List<ExternalCostItemVo> byNode = new ArrayList<>();
    private List<ExternalCostItemVo> byProduct = new ArrayList<>();
    private List<ExternalCostItemVo> byChannel = new ArrayList<>();
    private List<BudgetAlertVo> budgetAlerts = new ArrayList<>();
    private boolean budgetAlertRequired;
    private long withExternalDecisionCount;
    private long withoutExternalDecisionCount;
    private BigDecimal withExternalPassRate = BigDecimal.ZERO;
    private BigDecimal withoutExternalPassRate = BigDecimal.ZERO;
    private BigDecimal passRateLift = BigDecimal.ZERO;
    private BigDecimal withExternalBadRate = BigDecimal.ZERO;
    private BigDecimal withoutExternalBadRate = BigDecimal.ZERO;
    private BigDecimal badRateChange = BigDecimal.ZERO;
    private long withExternalMatureSamples;
    private long withoutExternalMatureSamples;
}
