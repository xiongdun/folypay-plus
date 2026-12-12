package org.dromara.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 生成还款计划(调用计息引擎)
 *
 * @author folypay
 */
@LiteflowComponent("repayPlan")
public class RepayPlanComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("planGenerated", true);
    }

}
