package com.folypay.risk.core.decision;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.core.strategy.StrategyArtifactDegradeException;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StageAssessment;
import com.folypay.risk.core.variable.ResolvedVariable;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LiteFlow 稳定技术主链共享的单次决策上下文。
 */
@Data
public class DecisionContext {

    private final RemoteRiskDecisionBo request;
    private final RiskDecision decision;
    private final long startNanos = System.nanoTime();
    private final List<String> executedSteps = new ArrayList<>();
    private final Map<String, StageTiming> stageTimings = new LinkedHashMap<>();
    private final Map<String, Long> stageStartNanos = new HashMap<>();
    private final Map<String, LocalDateTime> stageStartTimes = new HashMap<>();
    private long latencyBudgetMs;
    private Map<String, Object> variables = new LinkedHashMap<>();
    private Map<String, ResolvedVariable> resolvedVariables = new LinkedHashMap<>();
    private DecisionVersion version;
    private StrategyExecutionSession strategySession;
    private StrategyArtifactDegradeException artifactDegrade;
    private Long experimentId;
    private String experimentGroup;
    private StrategyExecutionResult strategyResult;
    private RiskAssessment assessment;
    private List<StageAssessment> stageAssessments = new ArrayList<>();
    private DecisionOutcome variableResolutionOutcome;
    private String variableResolutionReason;
    private final List<RiskDecisionRuleHit> ruleHits = new ArrayList<>();
    private final Map<RiskDecisionRuleHit, String> ruleHitNodeIds = new IdentityHashMap<>();
    private final List<RiskDecisionModel> modelResults = new ArrayList<>();
    private final Map<RiskDecisionModel, String> modelNodeIds = new IdentityHashMap<>();
    private final List<RiskDecisionNode> strategyNodes = new ArrayList<>();
    private boolean evidencePersisted;

    public DecisionContext(RemoteRiskDecisionBo request, RiskDecision decision) {
        this.request = request;
        this.decision = decision;
    }

    /**
     * 标记技术阶段开始，用于记录真实阶段耗时。
     *
     * @param stageId 技术节点编码
     */
    public void beginStage(String stageId) {
        stageStartNanos.putIfAbsent(stageId, System.nanoTime());
        stageStartTimes.putIfAbsent(stageId, LocalDateTime.now());
    }

    /**
     * 记录实际执行完成的技术节点及该阶段真实耗时。
     *
     * @param nodeId LiteFlow 节点编码
     */
    public void recordStep(String nodeId) {
        executedSteps.add(nodeId);
        long endNanos = System.nanoTime();
        long startNanos = stageStartNanos.computeIfAbsent(nodeId, ignored -> DecisionContext.this.startNanos);
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = stageStartTimes.computeIfAbsent(nodeId, ignored -> endTime);
        stageTimings.put(nodeId, new StageTiming(startTime, endTime, Math.max(0L, (endNanos - startNanos) / 1_000_000L)));
    }

    /**
     * 查询技术阶段耗时记录。
     *
     * @param nodeId 技术节点编码
     * @return 阶段耗时，未记录时返回 null
     */
    public StageTiming stageTiming(String nodeId) {
        return stageTimings.get(nodeId);
    }

    /**
     * 当前已耗时是否超过场景决策时延预算。
     *
     * @return 有预算且已超出时返回 true
     */
    public boolean budgetExceeded() {
        return latencyBudgetMs > 0 && elapsedMillis() > latencyBudgetMs;
    }

    /** 单个技术阶段的真实开始、结束时间与耗时。 */
    public record StageTiming(LocalDateTime startTime, LocalDateTime endTime, long costTimeMs) {
    }

    /** 追加一条真实规则或名单命中及其业务节点定位。 */
    public void addRuleHit(String nodeId, RiskDecisionRuleHit ruleHit) {
        ruleHits.add(ruleHit);
        ruleHitNodeIds.put(ruleHit, nodeId);
    }

    /** 追加一条阶段执行结论。 */
    public StageAssessment recordStage(StageAssessment stageAssessment) {
        if (stageAssessment != null) {
            stageAssessments.add(stageAssessment);
        }
        return stageAssessment;
    }

    /** 追加一次真实模型调用及其业务节点定位。 */
    public void addModelResult(String nodeId, RiskDecisionModel model) {
        modelResults.add(model);
        modelNodeIds.put(model, nodeId);
    }

    /**
     * 当前尝试总耗时。
     *
     * @return 毫秒数
     */
    public long elapsedMillis() {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }
}
