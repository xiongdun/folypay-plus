package com.folypay.risk.liteflow.decision;

import com.folypay.risk.core.decision.DecisionContext;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;

/**
 * 初始化单次决策技术上下文。
 */
@LiteflowComponent("decisionInit")
public class DecisionInitComponent extends NodeComponent {

    @Override
    public void process() {
        execute(getContextBean(DecisionContext.class));
    }

    /** 执行初始化节点。 */
    public void execute(DecisionContext context) {
        context.beginStage("decisionInit");
        context.getDecision().setExecutionMode("REAL");
        context.recordStep("decisionInit");
    }
}
