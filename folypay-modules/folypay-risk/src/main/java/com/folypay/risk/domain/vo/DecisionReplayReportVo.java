package com.folypay.risk.domain.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 确定性决策回放报告，明确区分一致、业务差异和制品/引擎失败。
 */
public record DecisionReplayReportVo(
    Long decisionId,
    String status,
    boolean consistent,
    String originalMachineResult,
    String originalFinalResult,
    String replayedResult,
    BigDecimal originalRiskScore,
    BigDecimal replayedRiskScore,
    String strategyVersion,
    String strategyArtifactHash,
    List<String> replayedNodeIds,
    List<ModelReplayResultVo> models,
    List<String> differences
) {
    public DecisionReplayReportVo {
        replayedNodeIds = replayedNodeIds == null ? List.of() : List.copyOf(replayedNodeIds);
        models = models == null ? List.of() : List.copyOf(models);
        differences = differences == null ? List.of() : List.copyOf(differences);
    }
}
