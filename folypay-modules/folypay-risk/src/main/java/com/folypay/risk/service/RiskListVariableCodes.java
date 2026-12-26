package com.folypay.risk.service;

import java.util.Set;

/**
 * 名单特征宽表暴露给策略与模型的离线变量编码。
 */
public final class RiskListVariableCodes {

    public static final Set<String> ALL = Set.of(
        "listScore", "listLevel", "listTier1HitCount", "listTier2HitCount", "listTier3HitCount",
        "listRecentHitDays", "listMaxSeverity", "tier1HitCount", "tier2HitCount", "tier3HitCount",
        "recentHitDays", "maxSeverity");

    private RiskListVariableCodes() {
    }

    public static boolean isListVariable(String code) {
        return code != null && ALL.contains(code);
    }
}
