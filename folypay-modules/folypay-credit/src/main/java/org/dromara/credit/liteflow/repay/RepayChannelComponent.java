package org.dromara.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 还款渠道处理(SPEI/OXXO/CARD)
 *
 * @author folypay
 */
@LiteflowComponent("channel")
public class RepayChannelComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("channelHandled", true);
    }

}
