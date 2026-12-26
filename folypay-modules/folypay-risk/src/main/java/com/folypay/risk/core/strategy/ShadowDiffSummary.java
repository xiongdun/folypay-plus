package com.folypay.risk.core.strategy;

import com.folypay.risk.domain.vo.RiskStrategyShadowDiffVo;

import java.util.List;
import java.util.Map;

/**
 * 影子执行差异按版本、产品、渠道、时间聚合结果及样本明细。
 */
public record ShadowDiffSummary(
    Long releaseId,
    String strategyVersion,
    long totalCount,
    long differenceCount,
    long failureCount,
    Map<String, Long> conclusionChangeDistribution,
    Map<String, Long> byVersion,
    Map<String, Long> byProduct,
    Map<String, Long> byChannel,
    Map<String, Long> byDate,
    List<RiskStrategyShadowDiffVo> samples
) {
    public ShadowDiffSummary {
        conclusionChangeDistribution = conclusionChangeDistribution == null ? Map.of()
            : Map.copyOf(conclusionChangeDistribution);
        byVersion = byVersion == null ? Map.of() : Map.copyOf(byVersion);
        byProduct = byProduct == null ? Map.of() : Map.copyOf(byProduct);
        byChannel = byChannel == null ? Map.of() : Map.copyOf(byChannel);
        byDate = byDate == null ? Map.of() : Map.copyOf(byDate);
        samples = samples == null ? List.of() : List.copyOf(samples);
    }
}
