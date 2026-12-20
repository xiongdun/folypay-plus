package com.folypay.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 绑定 KYC 进件上下文，实名认证与活体结果由进件快照和风险证据承载
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("kyc")
public class KycComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getCreditApply() == null || context.getCreditApply().getApplyNo() == null) {
            throw new com.folypay.common.core.exception.ServiceException("授信进件上下文不完整");
        }
        context.getVariables().put("kycApplyNo", context.getCreditApply().getApplyNo());
    }

}
