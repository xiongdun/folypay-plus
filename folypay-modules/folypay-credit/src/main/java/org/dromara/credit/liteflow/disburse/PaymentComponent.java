package org.dromara.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 调用支付通道放款(SPEI, 模拟)
 *
 * @author folypay
 */
@LiteflowComponent("payment")
public class PaymentComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("disburseTransNo", "SIM-SPEI-001");
    }

}
