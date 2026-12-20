package com.folypay.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 固定本次进件已提供的征信评分快照，不提供默认评分
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("buro")
public class BuroComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getCreditApply() != null) {
            context.getVariables().put("buroScore", context.getCreditApply().getBuroScore());
        }
    }

}
