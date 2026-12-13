package com.folypay.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 循环额度释放(恢复可用额度并记流水)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("lineRelease")
public class LineReleaseComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("lineReleased", true);
    }

}
