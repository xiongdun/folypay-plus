package org.dromara.credit.liteflow.postloan;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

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
        context.getVariables().put("collectionNotified", true);
    }

}
