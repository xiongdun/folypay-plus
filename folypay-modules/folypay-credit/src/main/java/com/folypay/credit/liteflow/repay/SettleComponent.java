package com.folypay.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.enums.RepayScheduleStatusEnum;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 结清处理(全部期次还清则借据结清)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("settle")
public class SettleComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        boolean settled = context.getRepaySchedules() != null && !context.getRepaySchedules().isEmpty()
            && context.getRepaySchedules().stream()
            .allMatch(schedule -> RepayScheduleStatusEnum.PAID.getCode().equals(schedule.getBizStatus()));
        context.getVariables().put("settled", settled);
    }

}
