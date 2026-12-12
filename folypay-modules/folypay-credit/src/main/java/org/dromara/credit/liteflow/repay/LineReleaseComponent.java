package org.dromara.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 循环额度释放(恢复可用额度并记流水)
 *
 * @author folypay
 */
@LiteflowComponent("lineRelease")
public class LineReleaseComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("lineReleased", true);
    }

}
