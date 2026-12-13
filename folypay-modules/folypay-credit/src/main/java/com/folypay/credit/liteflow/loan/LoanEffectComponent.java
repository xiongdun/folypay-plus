package com.folypay.credit.liteflow.loan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 用信生效(生成用信合同/借据)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("loanEffect")
public class LoanEffectComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("loanEffective", true);
    }

}
