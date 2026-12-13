package org.dromara.credit.liteflow.postloan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 逾期判定(到期未还转逾期并计罚息)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("overdue")
public class OverdueComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("overdueMarked", true);
    }

}
