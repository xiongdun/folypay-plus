package com.folypay.risk.liteflow.decision;

import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionOutcome;
import com.folypay.risk.core.decision.DecisionStrategyExecutor;
import com.folypay.risk.core.decision.RiskAssessment;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;

/**
 * 执行当前固定发布版本对应的真实策略；固定计算器只能由显式测试执行器注入。
 */
@RequiredArgsConstructor
@LiteflowComponent("strategyExecute")
public class StrategyExecuteComponent extends NodeComponent {

    private final DecisionStrategyExecutor strategyExecutor;

    @Override
    public void process() {
        execute(getContextBean(DecisionContext.class));
    }

    /** 执行策略计算节点。 */
    public void execute(DecisionContext context) {
        context.beginStage("strategyExecute");
        if (context.budgetExceeded()) {
            context.setAssessment(new RiskAssessment(DecisionOutcome.WAITING_DATA, null, null, null, null, null,
                java.util.List.of("LATENCY_BUDGET_EXCEEDED")));
        } else {
            strategyExecutor.execute(context);
        }
        context.recordStep("strategyExecute");
    }
}
