package com.folypay.risk.liteflow.decision;

import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionVersionResolver;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;

/**
 * 固定本次决策的全部版本指针。
 */
@RequiredArgsConstructor
@LiteflowComponent("versionResolve")
public class VersionResolveComponent extends NodeComponent {

    private final DecisionVersionResolver versionResolver;

    @Override
    public void process() {
        execute(getContextBean(DecisionContext.class));
    }

    /** 执行版本固定节点。 */
    public void execute(DecisionContext context) {
        context.beginStage("versionResolve");
        context.setVersion(versionResolver.resolve(context));
        context.recordStep("versionResolve");
    }
}
