package com.folypay.risk.core.strategy;

import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.mapper.RiskDecisionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * 从风险决策证据自动采集护栏指标，不依赖调用方手工传入观察值。
 */
@Component
@RequiredArgsConstructor
public class StrategyGuardrailMetricsCollector {

    private final RiskDecisionMapper decisionMapper;

    /** 按发布与观察窗口汇总样本数、通过率、命中率、错误率和P99时延。 */
    public StrategyGuardrailMetrics collect(Long releaseId, LocalDateTime startTime, LocalDateTime endTime) {
        if (releaseId == null) {
            throw new StrategyValidationException("护栏采集缺少发布ID");
        }
        List<RiskDecision> decisions = decisionMapper.selectByReleaseAndTime(releaseId, startTime, endTime);
        if (decisions == null || decisions.isEmpty()) {
            return new StrategyGuardrailMetrics(0L, BigDecimal.ZERO, BigDecimal.ZERO, 0L, BigDecimal.ZERO);
        }
        long sampleCount = decisions.size();
        long passCount = 0;
        long errorCount = 0;
        long hitCount = 0;
        List<Long> latencies = new java.util.ArrayList<>();
        for (RiskDecision decision : decisions) {
            if ("PASS".equals(decision.getRiskResult())) {
                passCount++;
            }
            if ("FAIL".equals(decision.getProcessStatus()) || (decision.getErrorCode() != null
                && !decision.getErrorCode().isBlank())) {
                errorCount++;
            }
            if (hasEffectiveHit(decision.getReasonCodes())) {
                hitCount++;
            }
            if (decision.getCostTime() != null && decision.getCostTime() >= 0) {
                latencies.add(decision.getCostTime());
            }
        }
        latencies.sort(Comparator.naturalOrder());
        long p99 = latencies.isEmpty() ? 0L
            : latencies.get(Math.min(latencies.size() - 1,
                (int) Math.ceil(latencies.size() * 0.99) - 1));
        return new StrategyGuardrailMetrics(sampleCount, rate(passCount, sampleCount),
            rate(errorCount, sampleCount), p99, rate(hitCount, sampleCount));
    }

    private boolean hasEffectiveHit(String reasonCodes) {
        if (reasonCodes == null || reasonCodes.isBlank()) {
            return false;
        }
        String normalized = reasonCodes.replace(" ", "");
        return !"[\"NO_RULE_HIT\"]".equals(normalized) && !"[]".equals(normalized);
    }

    private BigDecimal rate(long count, long sampleCount) {
        return BigDecimal.valueOf(count).divide(BigDecimal.valueOf(sampleCount), 6, RoundingMode.HALF_UP);
    }
}
