package org.dromara.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 授信生效(生成授信合同并开立额度账户)
 *
 * @author folypay
 */
@LiteflowComponent("creditEffect")
public class CreditEffectComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        // 授信生效由授信申请服务完成(生成合同+开额度)
        context.getVariables().put("creditEffective", true);
    }

}
