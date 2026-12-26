package com.folypay.risk.domain.bo;

import com.folypay.risk.service.ListEffectSample;
import com.folypay.risk.service.ListMonitorBaseline;
import com.folypay.risk.service.ListMonitorQuery;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 名单监控指标评估请求。
 */
public record RiskListMonitorEvaluateBo(
    List<ListMonitorQuery> queries,
    List<ListEffectSample> samples,
    ListMonitorBaseline baseline,
    LocalDateTime asOf
) {
}
