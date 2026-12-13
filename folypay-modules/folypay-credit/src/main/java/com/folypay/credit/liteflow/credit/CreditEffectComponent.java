package com.folypay.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 授信生效(生成授信合同并开立额度账户)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("creditEffect")
public class CreditEffectComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        // 授信生效由授信申请服务完成(生成合同+开额度)
        context.getVariables().put("creditEffective", true);
    }

}
