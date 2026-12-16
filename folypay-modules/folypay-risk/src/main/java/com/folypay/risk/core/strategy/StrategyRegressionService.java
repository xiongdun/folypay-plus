package com.folypay.risk.core.strategy;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 使用历史固定变量和原执行结果进行确定性策略回归。
 */
@Component
public class StrategyRegressionService {

    private final StrategyExecutor executor = new StrategyExecutor();

    /**
     * 执行历史样本回归并应用差异率门禁。
     *
     * @param candidate             候选不可变策略
     * @param samples               已批准历史样本
     * @param allowedDifferenceRate 批准的最大差异率(0至1)
     * @return 包含逐项差异的报告
     */
    public StrategyRegressionReport regress(CompiledStrategy candidate, List<StrategyRegressionSample> samples,
                                            BigDecimal allowedDifferenceRate) {
        if (candidate == null) {
            throw new StrategyValidationException("回归候选策略不能为空");
        }
        if (samples == null || samples.isEmpty()) {
            throw new StrategyValidationException("历史回归样本不能为空");
        }
        if (allowedDifferenceRate == null || allowedDifferenceRate.signum() < 0
            || allowedDifferenceRate.compareTo(BigDecimal.ONE) > 0) {
            throw new StrategyValidationException("允许差异率必须在0至1之间");
        }
        List<StrategyRegressionDifference> differences = new ArrayList<>();
        for (StrategyRegressionSample sample : samples) {
            if (sample == null || sample.sampleId() == null || sample.sampleId().isBlank()
                || sample.variables() == null || sample.expectedNodeIds() == null) {
                throw new StrategyValidationException("历史回归样本必须包含标识、固定变量和原执行结果");
            }
            List<String> actual = executor.execute(candidate, sample.variables());
            if (!actual.equals(sample.expectedNodeIds())) {
                differences.add(new StrategyRegressionDifference(sample.sampleId(), sample.expectedNodeIds(), actual));
            }
        }
        BigDecimal differenceRate = BigDecimal.valueOf(differences.size())
            .divide(BigDecimal.valueOf(samples.size()), 6, RoundingMode.HALF_UP);
        return new StrategyRegressionReport(samples.size(), differences.size(), differenceRate,
            allowedDifferenceRate, differenceRate.compareTo(allowedDifferenceRate) <= 0, differences);
    }
}
