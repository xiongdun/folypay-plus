package com.folypay.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 放款账户校验(CLABE有效性)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("accountCheck")
public class AccountCheckComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getLoanContract() != null && context.getLoanContract().getDisburseClabe() != null
            && !context.getLoanContract().getDisburseClabe().matches("\\d{18}")) {
            throw new com.folypay.common.core.exception.ServiceException("放款CLABE账户格式错误");
        }
    }

}
