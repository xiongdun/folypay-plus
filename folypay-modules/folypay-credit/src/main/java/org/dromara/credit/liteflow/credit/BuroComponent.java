package org.dromara.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 征信查询(Buro de Credito, 模拟返回评分)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("buro")
public class BuroComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("buroScore", 650);
    }

}
