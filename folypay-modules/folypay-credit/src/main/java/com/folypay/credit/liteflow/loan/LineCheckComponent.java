package com.folypay.credit.liteflow.loan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.common.core.utils.StringUtils;

/**
 * 额度校验(可用额度充足且状态正常)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("lineCheck")
public class LineCheckComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getCreditLine() != null) {
            if (StringUtils.notEquals("NORMAL", context.getCreditLine().getBizStatus())) {
                throw new com.folypay.common.core.exception.ServiceException("额度状态不可用");
            }
            if (context.getLoanApply() != null
                && context.getCreditLine().getAvailableAmount().compareTo(context.getLoanApply().getLoanAmount()) < 0) {
                throw new com.folypay.common.core.exception.ServiceException("可用额度不足");
            }
        }
    }

}
