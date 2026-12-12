package org.dromara.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 放款账户校验(CLABE有效性)
 *
 * @author folypay
 */
@LiteflowComponent("accountCheck")
public class AccountCheckComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getLoanContract() != null && context.getLoanContract().getDisburseClabe() != null
            && !context.getLoanContract().getDisburseClabe().matches("\\d{18}")) {
            throw new org.dromara.common.core.exception.ServiceException("放款CLABE账户格式错误");
        }
    }

}
