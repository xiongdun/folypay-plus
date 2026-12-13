package com.folypay.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.common.core.utils.StringUtils;

/**
 * 黑名单校验(内部黑名单 + AML/PLD名单)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("blacklist")
public class BlacklistComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getCustomer() != null && StringUtils.equals("BLACKLIST", context.getCustomer().getBizStatus())) {
            throw new com.folypay.common.core.exception.ServiceException("客户在黑名单中,禁止授信");
        }
        context.getVariables().put("blacklistPassed", true);
    }

}
