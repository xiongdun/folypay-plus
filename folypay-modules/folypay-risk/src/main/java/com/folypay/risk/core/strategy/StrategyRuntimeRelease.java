package com.folypay.risk.core.strategy;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 决策开始时加载的不可变发布与编译版本快照。
 */
public record StrategyRuntimeRelease(Long releaseId, Long strategyId, Long strategyVersionId,
                                     String strategyVersion, String artifactHash, String sceneCode,
                                     String releaseType, String releaseMode, String releaseStatus,
                                     String approvalStatus, Long productId, String channel,
                                     String customerGroup, BigDecimal trafficRate,
                                     LocalDateTime effectiveTime, LocalDateTime expireTime,
                                     CompiledStrategy compiledStrategy) {

    public StrategyRuntimeRelease {
        if (releaseId == null || strategyId == null || strategyVersionId == null || compiledStrategy == null) {
            throw new StrategyValidationException("发布运行快照缺少发布、版本或编译对象");
        }
        if (!compiledStrategy.artifactHash().equalsIgnoreCase(artifactHash)) {
            throw new StrategyValidationException("发布运行快照制品哈希不一致: " + releaseId);
        }
        if (!compiledStrategy.version().equals(strategyVersion)) {
            throw new StrategyValidationException("发布运行快照版本不一致: " + releaseId);
        }
        if (trafficRate == null || trafficRate.signum() < 0
            || trafficRate.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new StrategyValidationException("发布流量比例必须在0至100之间: " + releaseId);
        }
    }
}
