package com.folypay.credit.liteflow.postloan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 贷后催收任务(SMS/WhatsApp/邮件通知)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("collection")
public class CollectionComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getBizId() == null || context.getResult() == null) {
            throw new com.folypay.common.core.exception.ServiceException("催收记录尚未持久化");
        }
        context.getVariables().put("collectionRecordId", context.getResult());
    }

}
