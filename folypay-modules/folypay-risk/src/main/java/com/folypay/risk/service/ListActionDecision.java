package com.folypay.risk.service;

import java.util.List;

/**
 * 名单等级与产品形态动作矩阵输出，包含主动作、候选动作与证据版本。
 */
public record ListActionDecision(
    String listLevel,
    String productType,
    String primaryAction,
    List<String> actions,
    boolean rejectCandidate,
    boolean allowHardReject,
    String reason,
    String scoringVersion,
    Long featureId,
    String evidenceVersion
) {
    public ListActionDecision {
        actions = actions == null ? List.of() : List.copyOf(actions);
    }
}
