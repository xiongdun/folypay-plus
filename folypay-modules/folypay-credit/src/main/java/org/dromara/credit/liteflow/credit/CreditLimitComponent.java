package org.dromara.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 额度测算(按风控结果与还款能力核定额度)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("creditLimit")
public class CreditLimitComponent extends NodeComponent {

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
            context.getVariables().put("approveAmount", context.getCreditApply().getApplyAmount());
        }
    }

}
