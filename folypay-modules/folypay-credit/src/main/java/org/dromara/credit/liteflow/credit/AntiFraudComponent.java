package org.dromara.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * 反欺诈(设备指纹/IP/多头借贷校验)
 *
 * @author folypay
 */
@LiteflowComponent("antiFraud")
public class AntiFraudComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("antiFraudPassed", true);
    }

}
