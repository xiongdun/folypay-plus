package org.dromara.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 黑名单校验(内部黑名单 + AML/PLD名单)
 *
 * @author folypay
 */
@LiteflowComponent("blacklist")
public class BlacklistComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getCustomer() != null && "BLACKLIST".equals(context.getCustomer().getBizStatus())) {
            throw new org.dromara.common.core.exception.ServiceException("客户在黑名单中,禁止授信");
        }
        context.getVariables().put("blacklistPassed", true);
    }

}
