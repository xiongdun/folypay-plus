package com.folypay.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 额度占用并记录额度流水
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("lineOccupy")
public class LineOccupyComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("lineOccupied", true);
    }

}
