package com.folypay.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.liteflow.CreditFlowContext;
import lombok.RequiredArgsConstructor;

/**
 * 生成还款计划(调用计息引擎)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("repayPlan")
@RequiredArgsConstructor
public class RepayPlanComponent extends NodeComponent {

    private final RepayPlanEngine repayPlanEngine;

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getLoanContract() == null || context.getProduct() == null) {
            throw new ServiceException("还款计划节点缺少借据或产品");
        }
        RepayPlanResult plan = repayPlanEngine.generate(context.getLoanContract(),
            context.getProduct().getTaxRate(), context.getProduct().getFeeRate());
        context.getLoanContract().setTotalInterest(plan.getTotalInterest());
        context.getLoanContract().setTotalTax(plan.getTotalTax());
        context.getLoanContract().setTotalAmount(plan.getTotalAmount());
        context.setResult(plan);
    }

}
