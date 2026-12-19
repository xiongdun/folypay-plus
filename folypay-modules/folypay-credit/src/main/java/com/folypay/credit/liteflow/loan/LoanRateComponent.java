package com.folypay.credit.liteflow.loan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 利率费用试算(按产品利率与还款方式)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("loanRate")
public class LoanRateComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getLoanApply() != null) {
            context.getVariables().put("interestRate", context.getLoanApply().getInterestRate());
        }
    }

}
