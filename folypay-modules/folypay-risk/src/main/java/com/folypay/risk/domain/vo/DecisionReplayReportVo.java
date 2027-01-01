package com.folypay.risk.domain.vo;

import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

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
    List<String> differences,
    List<RemoteRiskDisposition> originalDispositions,
    List<RemoteRiskDisposition> replayedDispositions,
    RemoteRiskSuggestion originalSuggestion,
    RemoteRiskSuggestion replayedSuggestion,
    String originalDegradeCode,
    String replayedDegradeCode,
    List<String> originalReasonCodes,
    List<String> replayedReasonCodes,
    List<Map<String, Object>> replayedStages,
    List<String> skippedNodeIds
) {
    public DecisionReplayReportVo {
        replayedNodeIds = replayedNodeIds == null ? List.of() : List.copyOf(replayedNodeIds);
        models = models == null ? List.of() : List.copyOf(models);
        differences = differences == null ? List.of() : List.copyOf(differences);
        originalDispositions = originalDispositions == null ? List.of() : List.copyOf(originalDispositions);
        replayedDispositions = replayedDispositions == null ? List.of() : List.copyOf(replayedDispositions);
        originalReasonCodes = originalReasonCodes == null ? List.of() : List.copyOf(originalReasonCodes);
        replayedReasonCodes = replayedReasonCodes == null ? List.of() : List.copyOf(replayedReasonCodes);
        replayedStages = replayedStages == null ? List.of() : List.copyOf(replayedStages);
        skippedNodeIds = skippedNodeIds == null ? List.of() : List.copyOf(skippedNodeIds);
    }

    public DecisionReplayReportVo(Long decisionId, String status, boolean consistent, String originalMachineResult,
                                  String originalFinalResult, String replayedResult, BigDecimal originalRiskScore,
                                  BigDecimal replayedRiskScore, String strategyVersion, String strategyArtifactHash,
                                  List<String> replayedNodeIds, List<ModelReplayResultVo> models,
                                  List<String> differences, List<RemoteRiskDisposition> originalDispositions,
                                  List<RemoteRiskDisposition> replayedDispositions,
                                  RemoteRiskSuggestion originalSuggestion, RemoteRiskSuggestion replayedSuggestion,
                                  String originalDegradeCode, String replayedDegradeCode,
                                  List<String> originalReasonCodes, List<String> replayedReasonCodes) {
        this(decisionId, status, consistent, originalMachineResult, originalFinalResult, replayedResult,
            originalRiskScore, replayedRiskScore, strategyVersion, strategyArtifactHash, replayedNodeIds, models,
            differences, originalDispositions, replayedDispositions, originalSuggestion, replayedSuggestion,
            originalDegradeCode, replayedDegradeCode, originalReasonCodes, replayedReasonCodes,
            List.of(), List.of());
    }

    public DecisionReplayReportVo(Long decisionId, String status, boolean consistent, String originalMachineResult,
                                  String originalFinalResult, String replayedResult, BigDecimal originalRiskScore,
                                  BigDecimal replayedRiskScore, String strategyVersion, String strategyArtifactHash,
                                  List<String> replayedNodeIds, List<ModelReplayResultVo> models,
                                  List<String> differences, List<RemoteRiskDisposition> originalDispositions,
                                  List<RemoteRiskDisposition> replayedDispositions,
                                  RemoteRiskSuggestion originalSuggestion, RemoteRiskSuggestion replayedSuggestion,
                                  String originalDegradeCode, String replayedDegradeCode) {
        this(decisionId, status, consistent, originalMachineResult, originalFinalResult, replayedResult,
            originalRiskScore, replayedRiskScore, strategyVersion, strategyArtifactHash, replayedNodeIds, models,
            differences, originalDispositions, replayedDispositions, originalSuggestion, replayedSuggestion,
            originalDegradeCode, replayedDegradeCode, List.of(), List.of());
    }

    public DecisionReplayReportVo(Long decisionId, String status, boolean consistent, String originalMachineResult,
                                  String originalFinalResult, String replayedResult, BigDecimal originalRiskScore,
                                  BigDecimal replayedRiskScore, String strategyVersion, String strategyArtifactHash,
                                  List<String> replayedNodeIds, List<ModelReplayResultVo> models,
                                  List<String> differences) {
        this(decisionId, status, consistent, originalMachineResult, originalFinalResult, replayedResult,
            originalRiskScore, replayedRiskScore, strategyVersion, strategyArtifactHash, replayedNodeIds, models,
            differences, List.of(), List.of(), null, null, null, null);
    }
}
