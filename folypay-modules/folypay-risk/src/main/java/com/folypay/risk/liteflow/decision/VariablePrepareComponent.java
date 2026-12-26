package com.folypay.risk.liteflow.decision;

import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionVariablePreparer;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;

/**
 * 准备当前决策的独立变量快照。
 */
@RequiredArgsConstructor
@LiteflowComponent("variablePrepare")
public class VariablePrepareComponent extends NodeComponent {

    private final DecisionVariablePreparer variablePreparer;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

    @Override
    public void process() {
        execute(getContextBean(DecisionContext.class));
    }

    /** 执行变量准备节点。 */
    public void execute(DecisionContext context) {
        context.beginStage("variablePrepare");
        context.setVariables(variablePreparer.prepare(context));
        if (operationalMetrics != null) {
            int missing = (int) context.getVariables().values().stream().filter(java.util.Objects::isNull).count();
            operationalMetrics.recordVariableValues(context.getVariables().size(), missing);
        }
        context.recordStep("variablePrepare");
    }
}
