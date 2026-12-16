package com.folypay.risk.core.strategy;

import java.time.LocalDateTime;

/**
 * 单次决策开始时的路由快照。
 *
 * @param sceneCode     决策场景
 * @param productId     产品ID
 * @param channel       渠道
 * @param customerGroup 客群
 * @param routeKey      客户或业务请求的稳定路由键
 * @param decisionTime  决策时点
 */
public record StrategyRouteContext(String sceneCode, Long productId, String channel, String customerGroup,
                                   String routeKey, LocalDateTime decisionTime) {

    public StrategyRouteContext {
        if (sceneCode == null || sceneCode.isBlank()) {
            throw new StrategyValidationException("路由场景不能为空");
        }
        if (routeKey == null || routeKey.isBlank()) {
            throw new StrategyValidationException("稳定路由键不能为空");
        }
        if (decisionTime == null) {
            throw new StrategyValidationException("决策时点不能为空");
        }
        sceneCode = sceneCode.trim();
        routeKey = routeKey.trim();
    }
}
