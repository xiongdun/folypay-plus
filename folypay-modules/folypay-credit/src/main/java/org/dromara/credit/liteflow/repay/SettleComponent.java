package org.dromara.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 结清处理(全部期次还清则借据结清)
 *
 * @author folypay
 */
@LiteflowComponent("settle")
public class SettleComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("settled", true);
    }

}
