package org.dromara.credit.liteflow.loan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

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
        context.getVariables().put("rateCalculated", true);
    }

}
