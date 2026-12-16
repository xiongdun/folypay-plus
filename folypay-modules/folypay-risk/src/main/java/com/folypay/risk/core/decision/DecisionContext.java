package com.folypay.risk.core.decision;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import lombok.Data;

import java.util.ArrayList;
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
    private Map<String, Object> variables = new LinkedHashMap<>();
    private DecisionVersion version;
    private RiskAssessment assessment;
    private final List<RiskDecisionRuleHit> ruleHits = new ArrayList<>();
    private final List<RiskDecisionModel> modelResults = new ArrayList<>();
    private boolean evidencePersisted;

    public DecisionContext(RemoteRiskDecisionBo request, RiskDecision decision) {
        this.request = request;
        this.decision = decision;
    }

    /**
     * 记录实际执行完成的技术节点。
     *
     * @param nodeId LiteFlow 节点编码
     */
    public void recordStep(String nodeId) {
        executedSteps.add(nodeId);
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
