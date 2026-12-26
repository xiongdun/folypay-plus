package com.folypay.risk.core.variable;

import java.time.Duration;

/**
 * 单个窗口变量独立的统计窗口与基线配置。
 */
public record FeatureWindowSpec(
    String variableCode,
    String variableVersion,
    String factType,
    Statistic statistic,
    Duration window,
    Duration baselineWindow,
    int trendBuckets
) {
    public FeatureWindowSpec {
        if (variableCode == null || variableCode.isBlank() || variableVersion == null || variableVersion.isBlank()
            || factType == null || factType.isBlank() || statistic == null) {
            throw new IllegalArgumentException("窗口变量编码、版本、事实类型和统计口径不能为空");
        }
        if (window == null || window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("统计窗口必须大于0");
        }
        baselineWindow = baselineWindow == null || baselineWindow.isNegative() || baselineWindow.isZero()
            ? window : baselineWindow;
        if (trendBuckets <= 0) {
            trendBuckets = 4;
        }
    }

    /** 窗口统计口径。 */
    public enum Statistic {
        COUNT, SUM, AVG, MIN, MAX
    }
}
