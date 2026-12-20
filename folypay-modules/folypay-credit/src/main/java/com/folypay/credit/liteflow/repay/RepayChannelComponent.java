package com.folypay.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 还款渠道处理(SPEI/OXXO/CARD)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("channel")
public class RepayChannelComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getRepayApply() != null) {
            context.getVariables().put("payChannel", context.getRepayApply().getPayChannel());
        }
    }

}
