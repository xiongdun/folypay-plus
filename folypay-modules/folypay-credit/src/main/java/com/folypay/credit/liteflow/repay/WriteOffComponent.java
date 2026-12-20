package com.folypay.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.WriteOffEngine;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.liteflow.CreditFlowContext;
import lombok.RequiredArgsConstructor;

/**
 * 还款核销(按顺序冲抵本息费税)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("writeOff")
@RequiredArgsConstructor
public class WriteOffComponent extends NodeComponent {

    private final WriteOffEngine writeOffEngine;

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getRepayApply() == null || context.getRepaySchedules() == null) {
            throw new ServiceException("核销节点缺少还款申请或计划");
        }
        WriteOffResult result = writeOffEngine.writeOff(context.getRepaySchedules(),
            context.getRepayApply().getRepayAmount());
        context.setResult(result);
        context.getVariables().put("writeOffDone", true);
    }

}
