package com.folypay.risk.liteflow.decision;

import com.folypay.risk.core.decision.DecisionArbitrator;
import com.folypay.risk.core.decision.DecisionContext;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;

/**
 * 裁决处理状态、业务结果及风险建议。
 */
@RequiredArgsConstructor
@LiteflowComponent("decisionArbitrate")
public class DecisionArbitrateComponent extends NodeComponent {

    private final DecisionArbitrator arbitrator;

    @Override
    public void process() {
        execute(getContextBean(DecisionContext.class));
    }

    /** 执行裁决节点。 */
    public void execute(DecisionContext context) {
        context.beginStage("decisionArbitrate");
        arbitrator.arbitrate(context);
        context.recordStep("decisionArbitrate");
    }
}
