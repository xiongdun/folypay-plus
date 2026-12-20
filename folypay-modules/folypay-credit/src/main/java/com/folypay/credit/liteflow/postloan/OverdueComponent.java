package com.folypay.credit.liteflow.postloan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.enums.RepayScheduleStatusEnum;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 逾期判定(到期未还转逾期并计罚息)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("overdue")
public class OverdueComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getRepaySchedule() == null || !RepayScheduleStatusEnum.OVERDUE.getCode()
            .equals(context.getRepaySchedule().getBizStatus())) {
            throw new ServiceException("逾期节点尚未形成有效逾期状态");
        }
        context.getVariables().put("overdueDays", context.getVariables().get("days"));
        context.getVariables().put("overdueFee", context.getRepaySchedule().getOverdueFee());
    }

}
