package org.dromara.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 额度占用并记录额度流水
 *
 * @author folypay
 */
@LiteflowComponent("lineOccupy")
public class LineOccupyComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("lineOccupied", true);
    }

}
