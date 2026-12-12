package org.dromara.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 风控决策(调用风控服务, 模拟默认通过)
 *
 * @author folypay
 */
@LiteflowComponent("risk")
public class RiskComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        Object buro = context.getVariables().get("buroScore");
        context.getVariables().put("riskResult", "PASS");
        context.getVariables().put("riskScore", buro);
    }

}
