package com.folypay.risk.liteflow.decision;

import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.RiskAssessmentCalculator;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;

/**
 * 执行当前固定版本对应的纯风险策略计算。
 */
@RequiredArgsConstructor
@LiteflowComponent("strategyExecute")
public class StrategyExecuteComponent extends NodeComponent {

    private final RiskAssessmentCalculator assessmentCalculator;

    @Override
    public void process() {
        execute(getContextBean(DecisionContext.class));
    }

    /** 执行策略计算节点。 */
    public void execute(DecisionContext context) {
        context.setAssessment(assessmentCalculator.calculate(context.getVariables()));
        context.recordStep("strategyExecute");
    }
}
