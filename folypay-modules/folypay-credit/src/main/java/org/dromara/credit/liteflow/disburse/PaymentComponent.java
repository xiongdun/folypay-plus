package org.dromara.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 调用支付通道放款(SPEI, 模拟)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("payment")
public class PaymentComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("disburseTransNo", "SIM-SPEI-001");
    }

}
