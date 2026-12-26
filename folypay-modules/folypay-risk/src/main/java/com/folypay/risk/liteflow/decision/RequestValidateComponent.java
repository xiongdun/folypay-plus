package com.folypay.risk.liteflow.decision;

import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionRequestValidator;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;

/**
 * 校验场景必要上下文。
 */
@RequiredArgsConstructor
@LiteflowComponent("requestValidate")
public class RequestValidateComponent extends NodeComponent {

    private final DecisionRequestValidator validator;

    @Override
    public void process() {
        execute(getContextBean(DecisionContext.class));
    }

    /** 执行请求校验节点。 */
    public void execute(DecisionContext context) {
        context.beginStage("requestValidate");
        validator.validate(context.getRequest());
        context.recordStep("requestValidate");
    }
}
