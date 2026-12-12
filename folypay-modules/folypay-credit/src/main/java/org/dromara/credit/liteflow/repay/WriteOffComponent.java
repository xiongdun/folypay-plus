package org.dromara.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 还款核销(按顺序冲抵本息费税)
 *
 * @author folypay
 */
@LiteflowComponent("writeOff")
public class WriteOffComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("writeOffDone", true);
    }

}
