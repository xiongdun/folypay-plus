package org.dromara.credit.liteflow.loan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 用信生效(生成用信合同/借据)
 *
 * @author folypay
 */
@LiteflowComponent("loanEffect")
public class LoanEffectComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("loanEffective", true);
    }

}
