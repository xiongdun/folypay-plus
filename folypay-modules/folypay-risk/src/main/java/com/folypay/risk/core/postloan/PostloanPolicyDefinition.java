package com.folypay.risk.core.postloan;

import java.util.List;

/** 版本化贷后策略规范定义。 */
public record PostloanPolicyDefinition(
    Integer schemaVersion,
    Integer mediumThreshold,
    Integer highThreshold,
    Integer criticalThreshold,
    Integer overdueRiskDelta,
    Integer lostContactRisk,
    String missingBehaviorScorePath,
    String reason,
    List<ActionRule> actions
) {
    public PostloanPolicyDefinition {
        actions = actions == null ? null : List.copyOf(actions);
    }

    /** 等级对应的动作规则。 */
    public record ActionRule(String type, String minLevel, String maxLevel, String eventType) {
    }
}
